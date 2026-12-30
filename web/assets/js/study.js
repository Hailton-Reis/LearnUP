export const storageKey = "learnup:web:v1";
const maxAttempts = 1600;

export function emptyState() {
  return { version: 1, lastLesson: null, theme: "light", completed: [], attempts: [], pending: [], projects: [] };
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
  return {
    version: 1, lastLesson: value.lastLesson, theme: value.theme,
    completed: [...value.completed], attempts,
    pending: [...value.pending], projects: [...value.projects]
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
  return {
    ...local,
    lastLesson: local.lastLesson ?? incoming.lastLesson,
    completed: [...new Set([...local.completed, ...incoming.completed])],
    projects,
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
