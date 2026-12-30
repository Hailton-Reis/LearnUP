export const storageKey = "learnup:web:v1";
const maxAttempts = 1600;

export function emptyState() {
  return { version: 1, lastLesson: null, theme: "light", completed: [], attempts: [], pending: [], projects: [], lessonPosition: {} };
}

export function lessonSteps(lesson) {
  const concepts = lesson.sections.map((part, index) => ({ id: "conceito-" + (index + 1), type: "concept", value: part }));
  const challenges = lesson.exercises.map(value => ({ id: "pratica-" + value.id, type: "challenge", value }));
  const flow = [
    { id: "inicio", type: "intro" },
    ...concepts.slice(0, 2),
    { id: "exemplo", type: "example" },
    ...challenges.slice(0, 1),
    ...concepts.slice(2),
    ...challenges.slice(1),
    { id: "fechamento", type: "recap" }
  ];
  if (!lesson.sequence) return flow;
  const steps = new Map(flow.map(step => [step.id, step]));
  return lesson.sequence.map(id => steps.get(id));
}

export function lessonAttempts(state, lesson) {
  const ids = new Set(lesson.exercises.map(exercise => exercise.id));
  return latestAttempts({ attempts: state.attempts.filter(attempt => ids.has(attempt.exercise) && attempt.version === lesson.version) });
}

export function rememberLessonStep(state, lesson, step, now = Date.now()) {
  return {
    ...state, lastLesson: lesson.id,
    lessonPosition: { ...state.lessonPosition, [lesson.id]: { step, version: lesson.version, at: now } }
  };
}

export function resumeLessonStep(state, lesson) {
  const saved = state.lessonPosition[lesson.id];
  return saved?.version === lesson.version && lessonSteps(lesson).some(step => step.id === saved.step)
    ? saved.step : "inicio";
}

export function validateState(value, catalog) {
  const lessonIds = new Set(catalog.lessons.map(lesson => lesson.id));
  const projectIds = new Set(catalog.projects.map(project => project.id));
  const exercises = new Map(catalog.lessons.flatMap(lesson =>
    lesson.exercises.map(exercise => [exercise.id, lesson])));
  const uniqueKnownIds = (items, ids) =>
    Array.isArray(items) && items.length <= ids.size &&
    new Set(items).size === items.length && items.every(id => ids.has(id));

  if (!value || value.version !== 1 ||
      !(value.lastLesson === null || lessonIds.has(value.lastLesson)) ||
      !["light", "dark"].includes(value.theme) ||
      !uniqueKnownIds(value.completed, lessonIds) ||
      !uniqueKnownIds(value.pending, projectIds) ||
      !uniqueKnownIds(value.projects, projectIds) ||
      value.pending.some(id => value.projects.includes(id)) ||
      !Array.isArray(value.attempts) || value.attempts.length > maxAttempts) {
    throw new Error("O arquivo é incompatível com esta versão do LearnUP.");
  }

  const attemptIds = new Set();
  const attempts = value.attempts.map(attempt => {
    const lesson = attempt && exercises.get(attempt.exercise);
    if (!lesson || typeof attempt.id !== "string" ||
        !/^[\da-f-]{36}$/i.test(attempt.id) || attemptIds.has(attempt.id) ||
        !Number.isSafeInteger(attempt.version) || attempt.version < 1 || attempt.version > lesson.version ||
        typeof attempt.correct !== "boolean" ||
        !Number.isSafeInteger(attempt.at) || attempt.at < 0 || attempt.at > 8.64e15) {
      throw new Error("O arquivo contém uma tentativa inválida.");
    }
    attemptIds.add(attempt.id);
    const { id, exercise, version, correct, at } = attempt;
    return { id, exercise, version, correct, at };
  });
  const savedSteps = value.lessonPosition ?? {};
  if (typeof savedSteps !== "object" || Array.isArray(savedSteps) ||
      Object.keys(savedSteps).length > lessonIds.size) {
    throw new Error("O arquivo contém uma posição de aula inválida.");
  }
  const lessonPosition = Object.fromEntries(Object.entries(savedSteps).map(([id, saved]) => {
    const lesson = catalog.lessons.find(item => item.id === id);
    if (!lesson || !saved || typeof saved.step !== "string" || saved.step.length > 120 ||
        !Number.isSafeInteger(saved.version) || saved.version < 1 || saved.version > lesson.version ||
        !Number.isSafeInteger(saved.at) || saved.at < 0 || saved.at > 8.64e15 ||
        (saved.version === lesson.version && !lessonSteps(lesson).some(step => step.id === saved.step))) {
      throw new Error("O arquivo contém uma posição de aula incompatível.");
    }
    return [id, { step: saved.step, version: saved.version, at: saved.at }];
  }));
  return {
    version: 1, lastLesson: value.lastLesson, theme: value.theme,
    completed: [...value.completed], attempts,
    pending: [...value.pending], projects: [...value.projects], lessonPosition
  };
}

export function mergeStates(local, incoming) {
  const attempts = new Map(local.attempts.map(attempt => [attempt.id, attempt]));
  for (const attempt of incoming.attempts) {
    const existing = attempts.get(attempt.id);
    if (existing && Object.keys(attempt).some(key => existing[key] !== attempt[key])) {
      throw new Error("A mesma tentativa tem registros incompatíveis. Escolha qual arquivo deseja manter.");
    }
    attempts.set(attempt.id, attempt);
  }
  const projects = [...new Set([...local.projects, ...incoming.projects])];
  const lessonPosition = { ...local.lessonPosition };
  for (const [id, saved] of Object.entries(incoming.lessonPosition)) {
    if ((lessonPosition[id]?.at ?? -1) < saved.at) lessonPosition[id] = saved;
  }
  return {
    ...local,
    lastLesson: local.lastLesson ?? incoming.lastLesson,
    completed: [...new Set([...local.completed, ...incoming.completed])],
    projects, lessonPosition,
    pending: [...new Set([...local.pending, ...incoming.pending])].filter(id => !projects.includes(id)),
    attempts: [...attempts.values()].sort((a, b) => a.at - b.at).slice(-maxAttempts)
  };
}

export function grade(exercise, response) {
  switch (exercise.type) {
    case "choice":
      return response === exercise.answer;
    case "order":
      return Array.isArray(response) && [exercise.answer, ...(exercise.alternatives ?? [])].some(
        solution => response.length === solution.length && response.every((step, index) => step === solution[index])
      );
    case "fill":
      if (typeof response !== "string") return false;
      return exercise.language === "VBA" ? response.trim().toLowerCase() === exercise.answer.toLowerCase()
        : response.trim() === exercise.answer;
    case "output":
      return typeof response === "string" && response.trim() === exercise.answer;
    default:
      return false;
  }
}

export function gradeFields(exercise, formData) {
  return exercise.fields.map(field => {
    const text = formData.get("field-" + field.id);
    const normalize = value => field.ignoreCase ? value.trim().toLocaleLowerCase("pt-BR") : value.trim();
    const correct = typeof text === "string" && field.answers.some(answer => normalize(answer) === normalize(text));
    return { id: field.id, correct, message: correct ? field.feedback : field.retry };
  });
}

export function addAttempt(state, lesson, exercise, correct) {
  const attempt = {
    id: typeof crypto.randomUUID === "function" ? crypto.randomUUID() :
      Array.from(crypto.getRandomValues(new Uint8Array(18)), byte => byte.toString(16).padStart(2, "0")).join(""),
    exercise: exercise.id, version: lesson.version, correct, at: Date.now()
  };
  return { ...state, attempts: [...state.attempts, attempt].slice(-maxAttempts) };
}

export function latestAttempts(state) {
  const latest = new Map();
  for (const attempt of state.attempts) {
    if ((latest.get(attempt.exercise)?.at ?? -1) <= attempt.at) latest.set(attempt.exercise, attempt);
  }
  return latest;
}

export function studyPlan(catalog, state, requestedTrack) {
  const published = catalog.tracks.filter(track => track.status === "publicado");
  const previousTrack = published.find(track => track.modules.some(module => module.lessons.includes(state.lastLesson)));
  const track = published.find(item => item.id === requestedTrack) ?? previousTrack ?? published[0];
  const open = track.modules.find(module => module.lessons.includes(state.lastLesson) && !state.completed.includes(state.lastLesson));
  const remaining = track.modules.find(module => module.lessons.some(id => !state.completed.includes(id)) ||
    (module.project && !state.projects.includes(module.project)));
  const module = open ?? remaining ?? track.modules.at(-1);
  const lessons = module.lessons.map(id => catalog.lessons.find(lesson => lesson.id === id));
  const lesson = lessons.find(item => item.id === state.lastLesson && !state.completed.includes(item.id)) ??
    lessons.find(item => !state.completed.includes(item.id));
  const project = !lesson && catalog.projects.find(item => item.id === module.project && !state.projects.includes(item.id));
  return { track, module, lessons, lesson, project };
}

export function quickPracticeQueue(catalog, state, trackId, limit = 3) {
  const { track, lessons, lesson } = studyPlan(catalog, state, trackId);
  const knownIds = new Set(catalog.lessons.flatMap(item => item.exercises.map(exercise => exercise.id)));
  const latest = latestAttempts(state);
  const review = [...latest.values()].filter(attempt => !attempt.correct && knownIds.has(attempt.exercise))
    .sort((first, second) => first.at - second.at).map(attempt => attempt.exercise);
  const completed = catalog.lessons.filter(item => track.modules.some(module => module.lessons.includes(item.id)) &&
    (state.completed.includes(item.id) || item.id === state.lastLesson));
  const suggested = [lesson, ...completed, ...lessons].filter(Boolean).flatMap(item => item.exercises.map(exercise => exercise.id));
  return [...new Set([...review, ...suggested])].slice(0, limit);
}

export function validatePracticeRun(run, catalog) {
  const known = new Set(catalog.lessons.flatMap(lesson => lesson.exercises.map(exercise => exercise.id)));
  if (!run || !Array.isArray(run.queue) || !run.queue.length || run.queue.length > 3 ||
      new Set(run.queue).size !== run.queue.length || !run.queue.every(id => known.has(id)) ||
      !Number.isInteger(run.index) || run.index < 0 || run.index > run.queue.length ||
      !run.results || typeof run.results !== "object" || Array.isArray(run.results)) return null;
  const results = Object.entries(run.results);
  if (results.some(([id, correct]) => !run.queue.includes(id) || typeof correct !== "boolean") ||
      !run.queue.slice(0, run.index).every(id => Object.hasOwn(run.results, id))) return null;
  return { queue: [...run.queue], index: run.index, results: Object.fromEntries(results) };
}
