import { addAttempt, emptyState, grade, gradeFields, latestAttempts, lessonAttempts, lessonSteps, mergeStates, rememberLessonStep, resumeLessonStep, storageKey, validateState } from "./study.js";

const main = document.querySelector("#main");
const nav = document.querySelector("#navigation");
const notice = document.querySelector("#notice");
const themeButton = document.querySelector("#theme-toggle");
const navigation = [
  ["", "Início", "home"], ["cursos", "Cursos", "book"], ["praticar", "Praticar", "target"],
  ["laboratorio", "Laboratório", "code"], ["progresso", "Progresso", "chart"]
];
const icons = {
  home: '<path d="m3 10 9-7 9 7v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM9 21v-7h6v7"/>',
  book: '<path d="M12 6C9 4 6 4 3 5v14c3-1 6-1 9 1 3-2 6-2 9-1V5c-3-1-6-1-9 1Zm0 0v14"/>',
  target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/>',
  code: '<path d="m8 6-6 6 6 6m8-12 6 6-6 6M14 4l-4 16"/>',
  chart: '<path d="M3 3v18h18M8 16v-4m5 4V8m5 8V5"/>',
  table: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M9 9v11m6-11v11M3 14h18"/>',
  layers: '<path d="m12 3 9 5-9 5-9-5 9-5Zm-9 9 9 5 9-5M3 16l9 5 9-5"/>',
  arrow: '<path d="M4 12h15m-6-6 6 6-6 6"/>',
  back: '<path d="M20 12H5m6 6-6-6 6-6"/>',
  flag: '<path d="M5 21V4m0 1c4-5 9 4 14 0v9c-5 4-10-5-14 0"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/>',
  moon: '<path d="M21 14a9 9 0 1 1-11-11 7 7 0 0 0 11 11Z"/>',
  check: '<path d="m4 12 5 5L20 6"/>',
  input: '<path d="M3 12h13m-5-5 5 5-5 5m4-13h6v16h-6"/>',
  output: '<path d="M21 12H8m5-5-5 5 5 5M9 4H3v16h6"/>'
};
const deviceLabels = {
  universal: "Celular e PC", desktop_recommended: "PC recomendado",
  external_environment_required: "Ambiente externo"
};
const exerciseLabels = {
  choice: "Escolha uma resposta", fill: "Complete o código", output: "Preveja a saída", order: "Ordene as linhas", fields: "Análise guiada"
};

let catalog;
let state = emptyState();
let localReadFailed = false;
const esc = value => String(value).replace(/[&<>"']/g, symbol =>
  ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[symbol]);
const routeTo = (page = "", id = "") => "#/" + page + (id ? "/" + encodeURIComponent(id) : "");
const lessonLink = lesson => routeTo("aula", lesson.id);

function trackForLesson(id) {
  return catalog.tracks.find(track => track.modules.some(module => module.lessons.includes(id)));
}

function icon(name) {
  return `<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${icons[name]}</svg>`;
}

function tell(message) {
  notice.textContent = message;
  notice.hidden = !message;
}

function save(nextState, message = "") {
  state = nextState;
  if (localReadFailed) {
    tell("A cópia anterior está preservada. Confira um backup em Progresso para voltar a gravar neste navegador.");
    return;
  }
  try {
    localStorage.setItem(storageKey, JSON.stringify(nextState));
    if (message) tell(message);
  } catch {
    tell("O navegador não gravou o progresso. Exporte uma cópia em Progresso antes de fechar a página.");
  }
}

function setTheme() {
  document.documentElement.dataset.theme = state.theme;
  const action = state.theme === "dark" ? "Ativar tema claro" : "Ativar tema escuro";
  themeButton.innerHTML = icon(state.theme === "dark" ? "sun" : "moon");
  themeButton.setAttribute("aria-label", action);
  themeButton.title = action;
}

function button(link, label, variant = "", withArrow = false) {
  return `<a class="button ${variant}" href="${esc(link)}">${esc(label)}${withArrow ? icon("arrow") : ""}</a>`;
}

function heading(title, description = "") {
  return `<header class="page-heading"><h1>${esc(title)}</h1>${description ? `<p>${esc(description)}</p>` : ""}</header>`;
}

function section(title, body) {
  return `<section class="section"><div class="section-head"><h2 class="section-title">${esc(title)}</h2></div>${body}</section>`;
}

function trackCards() {
  return `<div class="grid">${catalog.tracks.map(track => `<article class="card">
    <span class="card-symbol">${icon(track.icon)}</span>
    <h3>${esc(track.title)}</h3><p>${esc(track.description)}</p>
    ${track.status === "publicado"
      ? `<p class="meta">${track.modules.length} ${track.modules.length === 1 ? "módulo" : "módulos"} · ${track.modules.flatMap(module => module.lessons).length} aulas</p>
        ${button(routeTo("cursos", track.id), "Abrir trilha", "button--plain", true)}`
      : '<span class="badge">Planejado</span>'}
  </article>`).join("")}</div>`;
}

function home() {
  const track = trackForLesson(state.lastLesson) ?? catalog.tracks[0];
  const trackLessons = new Set(track.modules.flatMap(module => module.lessons));
  const next = catalog.lessons.find(lesson => trackLessons.has(lesson.id) && !state.completed.includes(lesson.id));
  const resume = catalog.lessons.find(lesson => lesson.id === state.lastLesson && !state.completed.includes(lesson.id)) ?? next;
  const project = [...track.modules].reverse().map(module => catalog.projects.find(item => item.id === module.project))
    .find(item => !state.projects.includes(item.id));
  const action = resume
    ? button(lessonLink(resume), state.lastLesson === resume.id ? "Retomar aula" : "Começar a estudar", "button--hero", true)
    : project ? button(routeTo("laboratorio", project.id), "Abrir miniprojeto", "button--hero", true)
      : button(routeTo("cursos"), "Escolher outra trilha", "button--hero", true);
  const current = resume?.title ?? project?.title ?? "Você concluiu os módulos disponíveis desta trilha";
  const minutes = resume?.minutes ?? project?.minutes;
  const savedStep = resume && resumeLessonStep(state, resume);
  const savedProgress = savedStep && savedStep !== "inicio"
    ? lessonSteps(resume).findIndex(step => step.id === savedStep) + 1 : 0;
  return `<section class="hero">
      <div class="hero-copy">
        <span class="hero-label">${esc(track.title)}</span>
        <h1>Aprenda a automatizar.</h1>
        <p>${esc(current)}${savedProgress ? ` · Etapa ${savedProgress} de ${lessonSteps(resume).length}` :
          minutes ? ` · ${minutes} min` : ""}</p>
        ${action}
      </div>
      <div class="flow" aria-label="Exemplo de entrada, processamento e saída">
        <div class="flow-step">${icon("input")}<strong>Entrada</strong><code>3 unidades × R$ 12</code></div>
        <div class="flow-step">${icon("code")}<strong>Regra</strong><code>quantidade * preço</code></div>
        <div class="flow-step">${icon("output")}<strong>Saída</strong><code>Total: R$ 36</code></div>
      </div>
    </section>
    ${section("Trilhas de estudo", trackCards())}
    ${state.pending.length ? section("Prática pendente", projectCards(catalog.projects.filter(p => state.pending.includes(p.id)))) : ""}`;
}

function lessonList(lessons, current = null) {
  return `<ol class="lesson-list">${lessons.map(lesson => `<li>
      <a class="lesson-link" href="${lessonLink(lesson)}"${current === lesson.id ? ' aria-current="true"' : ""}>
        ${icon(state.completed.includes(lesson.id) ? "check" : "book")}
        <span>${esc(lesson.title)}</span>${current ? "" : `<span class="duration">${lesson.minutes} min</span>`}
      </a></li>`).join("")}</ol>`;
}

function courses(trackId) {
  const track = catalog.tracks.find(item => item.id === trackId && item.status === "publicado");
  if (!track) return heading("Cursos", "Explore as trilhas e veja o que já está disponível para estudar.") + trackCards();
  return heading(track.title, track.description) + track.modules.map(module => {
    const lessons = module.lessons.map(id => catalog.lessons.find(lesson => lesson.id === id));
    const project = catalog.projects.find(item => item.id === module.project);
    return `<section class="module">
      <div class="meta"><span class="badge">${esc(module.id.toUpperCase())}</span><span>${lessons.length} aulas · 1 miniprojeto</span></div>
      <h2>${esc(module.title)}</h2><p>${esc(module.description)}</p>
      ${lessonList(lessons)}
      ${button(routeTo("laboratorio", project.id), project.title, "button--plain")}
    </section>`;
  }).join("");
}

function codeBlock(code, label = "Python") {
  const lines = String(code).split("\n").map(line => {
    if (!["Python", "VBA"].includes(label)) return esc(line);
    const tokens = label === "Python" ? /(#.*|'[^']*'|"[^"]*"|\bprint\b)/g
      : /("(?:""|[^"])*"|'.*|\b(?:Option Explicit|Public Sub|End Sub|Dim|Set|As|MsgBox|CLng|CStr)\b)/gi;
    return line.split(tokens).map((part, index) => {
      if (index % 2 === 0) return esc(part);
      const syntax = part.startsWith("#") || (label === "VBA" && part.startsWith("'"))
        ? "comment" : /^[\x22\x27]/.test(part) ? "string" : "call";
      return `<span class="syntax-${syntax}">${esc(part)}</span>`;
    }).join("");
  }).join("\n");
  return `<div class="code-block">
    <div class="code-top"><span>${esc(label)}</span><button type="button" class="copy" data-copy>Copiar</button></div>
    <pre tabindex="0" aria-label="${esc(label)}"><code>${lines}</code></pre>
  </div>`;
}

function exhibitTable(exhibit) {
  if (!exhibit) return "";
  return `<div class="table-scroll exercise-exhibit" tabindex="0" role="region" aria-label="${esc(exhibit.caption)}">
    <table class="trace">
      <caption>${esc(exhibit.caption)}</caption>
      <thead><tr>${exhibit.columns.map(label => `<th scope="col">${esc(label)}</th>`).join("")}</tr></thead>
      <tbody>${exhibit.rows.map(([label, ...cells]) =>
        `<tr><th scope="row">${esc(label)}</th>${cells.map(value => `<td>${esc(value)}</td>`).join("")}</tr>`
      ).join("")}</tbody>
    </table>
  </div>`;
}

function fieldControls(exercise) {
  return `<div class="guided-fields">${exercise.fields.map(field => {
    const id = `field-${exercise.id}-${field.id}`;
    return `<div class="guided-field">
      <label for="${esc(id)}">${esc(field.label)}</label>
      <input id="${esc(id)}" type="text" name="field-${esc(field.id)}"
        inputmode="${field.numeric ? "numeric" : "text"}" maxlength="180" required autocomplete="off"
        autocapitalize="off" spellcheck="false" aria-describedby="${esc(id)}-result">
      <p id="${esc(id)}-result" class="feedback" data-field-result="${esc(field.id)}" hidden></p>
    </div>`;
  }).join("")}</div>`;
}

function tileBank(exercise) {
  return `<div class="assembly">
    <p class="assembly-label">Seu código</p>
    <ol class="assembly-lines" data-assembly aria-label="Linhas na ordem escolhida"></ol>
    <p class="assembly-empty" data-assembly-empty>Toque em uma linha para adicioná-la aqui.</p>
    <p class="assembly-label">Linhas disponíveis</p>
    <p class="muted" data-bank-empty hidden>Todas as linhas foram usadas. Toque em uma linha montada para retirar.</p>
    <div class="tile-bank" aria-label="Linhas disponíveis">${exercise.items.map(item =>
      `<button type="button" class="code-tile" data-add-line="${esc(item.id)}"><code>${esc(item.text)}</code></button>`).join("")}</div>
    <p class="sr-only" role="status" data-order-status></p>
  </div>`;
}

function exerciseForm(exercise, index, guided = false) {
  let control;
  if (exercise.type === "choice") {
    control = `<div class="options">${exercise.options.map(option =>
      `<label class="option"><input type="radio" name="answer" value="${esc(option.id)}" required>
        <span>${esc(option.text)}</span></label>`).join("")}</div>`;
  } else if (exercise.type === "order" && guided) {
    control = tileBank(exercise);
  } else if (exercise.type === "order") {
    control = `<ol class="order-list" aria-label="Ordem das linhas">${exercise.items.map(item =>
      `<li data-step="${esc(item.id)}"><div class="order-item"><code>${esc(item.text)}</code>
        <div class="toolbar">
          <button type="button" data-move="-1" aria-label="${esc("Subir: " + item.text)}">↑</button>
          <button type="button" data-move="1" aria-label="${esc("Descer: " + item.text)}">↓</button>
        </div></div></li>`).join("")}</ol><p class="sr-only" role="status" data-order-status></p>`;
  } else if (exercise.type === "fields") {
    control = fieldControls(exercise);
  } else {
    control = `<label class="code-input">Sua resposta
      <input type="text" name="answer" maxlength="180" required autocomplete="off" autocapitalize="off" spellcheck="false"
        inputmode="${exercise.type === "output" && /^\d+$/.test(exercise.answer) ? "numeric" : "text"}">
    </label>${guided && exercise.tokens ? `<div class="tile-bank" aria-label="Sugestões para completar">${exercise.tokens.map(token =>
      `<button type="button" class="code-tile" data-answer-token="${esc(token)}" aria-pressed="false"><code>${esc(token)}</code></button>`
    ).join("")}</div>` : ""}`;
  }
  return `<form class="exercise" data-exercise="${esc(exercise.id)}"${guided ? ' id="guide-exercise" data-guide-exercise' : ""}>
    ${guided ? "" : `<p class="meta">${index + 1} · ${exerciseLabels[exercise.type]} · ${esc(exercise.skill)}</p>`}
    <fieldset>
      <legend>${esc(exercise.prompt)}</legend>
      ${exhibitTable(exercise.exhibit)}
      ${exercise.code ? codeBlock(exercise.code, exercise.language ?? "Python") : ""}
      ${control}
    </fieldset>
    <div class="toolbar">
      ${guided ? "" : '<button type="submit" class="button">Conferir resposta</button>'}
      <button type="button" class="button button--plain" data-hint${guided ? ' aria-expanded="false" aria-controls="guide-hint"' : ""}>Ver pista</button>
    </div>
    ${guided ? '<p id="guide-hint" class="feedback" data-guide-hint role="status" hidden></p>' : ""}
    <p class="feedback" data-feedback role="status" hidden></p>
    ${guided || exercise.type === "fields" ? `<details data-worked-answer hidden>
      <summary>Ver resolução comentada</summary>
      <p>${esc(exercise.explanation)}</p>
    </details>` : ""}
  </form>`;
}

function lessonSection(part) {
  return `<h2>${esc(part.heading)}</h2><p>${esc(part.body)}</p>
    ${part.commands?.map(command => codeBlock(command.text, command.label)).join("") ?? ""}
    ${part.note ? `<p class="muted">${esc(part.note)}</p>` : ""}`;
}

function traceTable(trace, label = "Valor do total") {
  if (!trace) return "";
  return `<div class="table-scroll"><table class="trace">
    <caption>Rastreio do exemplo</caption>
    <thead><tr><th scope="col">Instrução</th><th scope="col">${esc(label)}</th><th scope="col">Linha exibida</th></tr></thead>
    <tbody>${trace.map(row => `<tr><th scope="row"><code>${esc(row.instruction)}</code></th>
      <td>${esc(row.value)}</td><td>${esc(row.output)}</td></tr>`).join("")}</tbody>
  </table></div>`;
}

function tracePlayer(lesson) {
  if (!lesson.trace) return "";
  return `<section class="guide-trace" data-trace-index="0" aria-label="Simulação do exemplo">
    <div class="guide-trace-head"><strong>Simulação linha a linha</strong>
      <span class="muted" role="status" data-trace-status>Linha 0 de ${lesson.trace.length}</span></div>
    <p class="guide-trace-code"><code data-trace-instruction>Ainda não passou pela primeira linha.</code></p>
    <dl><div><dt>${esc(lesson.traceLabel ?? "Valor do total")}</dt><dd data-trace-value>—</dd></div>
      <div><dt>Saída acumulada</dt><dd data-trace-output>—</dd></div></dl>
    <div class="toolbar">
      <button type="button" class="button button--plain" data-trace-next>Avançar uma linha</button>
      <button type="button" class="button button--subtle" data-trace-reset disabled>Reiniciar</button>
    </div>
  </section>`;
}

function updateTrace(panel, lesson, index) {
  const trace = lesson.trace;
  const current = trace[index - 1];
  panel.dataset.traceIndex = String(index);
  panel.querySelector("[data-trace-instruction]").textContent = current?.instruction ?? "Ainda não passou pela primeira linha.";
  panel.querySelector("[data-trace-value]").textContent = current?.value ?? "—";
  panel.querySelector("[data-trace-output]").textContent = trace.slice(0, index).map(row => row.output)
    .filter(line => line !== "—").join("\n") || "—";
  panel.querySelector("[data-trace-status]").textContent = current
    ? `Linha ${index} de ${trace.length}. ${current.instruction}. ${lesson.traceLabel ?? "Valor do total"}: ${current.value}.`
    : `Linha 0 de ${trace.length}.`;
  const next = panel.querySelector("[data-trace-next]");
  const reset = panel.querySelector("[data-trace-reset]");
  next.disabled = index === trace.length;
  reset.disabled = index === 0;
  if (next.disabled) reset.focus();
  if (reset.disabled) next.focus();
}

function lessonContext(lesson) {
  const track = trackForLesson(lesson.id);
  const module = track.modules.find(item => item.lessons.includes(lesson.id));
  const lessons = module.lessons.map(id => catalog.lessons.find(item => item.id === id));
  return { track, module, lessons, next: lessons[lessons.indexOf(lesson) + 1] };
}

function guideRecap(lesson, attempts) {
  const answered = lesson.exercises.filter(exercise => attempts.has(exercise.id)).length;
  const correct = lesson.exercises.filter(exercise => attempts.get(exercise.id)?.correct).length;
  const toReview = answered - correct;
  return `<section class="guide-card guide-recap">
    <div class="guide-recap-icon">${icon("flag")}</div>
    <h1>${state.completed.includes(lesson.id) ? "Aula concluída" : "O que ficou da aula?"}</h1>
    <p>${esc(lesson.review)}</p>
    <dl class="guide-score">
      <div><dt>Acertos</dt><dd>${correct} de ${lesson.exercises.length}</dd></div>
      <div><dt>Para revisar</dt><dd>${toReview}</dd></div>
    </dl>
    ${toReview ? '<p class="muted">Os desafios que pedem reforço ficam em Praticar → Para revisar.</p>' : ""}
    <details><summary>Rever termos da aula</summary><dl class="term-list">
      ${Object.entries(lesson.terms).map(([term, meaning]) => `<dt lang="en">${esc(term)}</dt><dd>${esc(meaning)}</dd>`).join("")}
    </dl></details>
  </section>`;
}

function guidePage(lesson) {
  const { track, module, next } = lessonContext(lesson);
  const steps = lessonSteps(lesson);
  const index = steps.findIndex(step => step.id === resumeLessonStep(state, lesson));
  const step = steps[index];
  const attempts = lessonAttempts(state, lesson);
  const attempt = attempts.get(step.value?.id);
  const after = steps[index + 1]?.id;
  const before = steps[index - 1]?.id;
  const completed = state.completed.includes(lesson.id);
  let stage, action;
  const advance = (id, label, extra = "") =>
    `<button class="button guide-next" type="button" data-guide-step="${esc(id)}" ${extra}>${label} ${icon("arrow")}</button>`;

  switch (step.type) {
    case "intro":
      stage = `<section class="guide-card guide-intro"><span class="guide-emblem">${icon("code")}</span>
        <h1>${esc(lesson.title)}</h1><p>${esc(lesson.objective)}</p>
        <div class="guide-think"><strong>Antes de começar</strong><p>${esc(lesson.recall)}</p></div></section>`;
      action = advance(after, "Começar aula");
      break;
    case "concept":
      stage = `<section class="guide-card"><h1>${esc(step.value.heading)}</h1><p>${esc(step.value.body)}</p>
        ${step.value.commands?.map(command => codeBlock(command.text, command.label)).join("") ?? ""}
        ${step.value.note ? `<p class="muted">${esc(step.value.note)}</p>` : ""}</section>`;
      action = advance(after, "Continuar");
      break;
    case "example":
      stage = `<section class="guide-card"><h1>Preveja o resultado</h1>
        <p>Antes de revelar a saída, percorra o exemplo e faça sua previsão.</p>
        ${lesson.example.environment ? `<p class="muted">${esc(lesson.example.environment)}</p>` : ""}
        ${codeBlock(lesson.example.code, lesson.example.language)}
        ${tracePlayer(lesson)}
        <details class="guide-reveal"><summary>Revelar saída esperada</summary>
          ${codeBlock(lesson.example.output, "Saída esperada")}${traceTable(lesson.trace, lesson.traceLabel)}</details></section>`;
      action = advance(after, "Ir para a prática");
      break;
    case "challenge":
      stage = `<section class="guide-card guide-challenge">
        <h1>${exerciseLabels[step.value.type]}</h1>${exerciseForm(step.value, 0, true)}
        ${attempt?.correct ? '<p class="feedback" data-guide-previous>Você já acertou este desafio. Pode continuar ou tentar de novo.</p>' : ""}
      </section>`;
      action = `<button type="submit" class="button" form="guide-exercise" data-guide-check>Conferir resposta</button>
        ${advance(after, "Continuar", attempt?.correct ? 'data-guide-advance' : 'data-guide-advance hidden')}
        <button type="button" class="button button--plain guide-defer" data-guide-step="${esc(after)}" data-guide-defer
          ${attempt?.correct === false ? "" : "hidden"}>Revisar depois</button>`;
      break;
    case "recap":
      stage = guideRecap(lesson, attempts);
      action = completed
        ? button(next ? lessonLink(next) : routeTo("laboratorio", module.project), next ? "Próxima aula" : "Abrir miniprojeto", "", true)
          + advance("inicio", "Rever aula", 'data-guide-restart')
        : '<button type="button" class="button guide-next" data-guide-finish>Concluir aula</button>';
      break;
  }

  return `<div class="guide" data-guide-lesson="${esc(lesson.id)}">
    <header class="guide-header">
      <div class="guide-topline">
        <a class="guide-exit" href="${routeTo("cursos", track.id)}">${icon("back")} <span>Trilha</span></a>
        <div class="guide-id"><span>${esc(module.id.toUpperCase())} · ${esc(track.title)}</span><strong>${esc(lesson.title)}</strong></div>
        <a class="guide-reference" href="${routeTo("material", lesson.id)}">${icon("book")} <span>Material completo</span></a>
      </div>
      <div class="guide-progress" role="progressbar" aria-label="Progresso da sessão" aria-valuemin="0" aria-valuemax="${steps.length}"
        aria-valuenow="${index + 1}" aria-valuetext="Etapa ${index + 1} de ${steps.length}">
        ${steps.map((item, order) => `<span class="guide-segment${order < index ? " done" : order === index ? " current" : ""}" aria-hidden="true"></span>`).join("")}
      </div>
      <div class="guide-step-label"><span>Etapa ${index + 1} de ${steps.length}</span><span>${step.type === "challenge" ? "Prática" : lesson.minutes + " min de aula"} </span></div>
    </header>
    <div class="guide-stage">${stage}</div>
    <footer class="guide-footer">
      ${before ? `<button type="button" class="button button--plain guide-back" data-guide-step="${esc(before)}" aria-label="Etapa anterior">${icon("back")}</button>` : ""}
      <div class="guide-primary">${action}</div>
    </footer>
  </div>`;
}

function lessonPage(lesson) {
  const { module, lessons, next } = lessonContext(lesson);
  const previous = lesson.prerequisites.map(id => catalog.lessons.find(item => item.id === id));
  const completed = state.completed.includes(lesson.id);
  return heading(lesson.title, lesson.objective) +
    `<div class="toolbar material-toolbar">${button(lessonLink(lesson), "Abrir aula guiada", "button--plain", true)}</div>` + `<div class="reader">
    <div class="reader-main">
      <section class="lesson-body">
        <p class="meta"><span class="badge">${deviceLabels[lesson.device]}</span> ${lesson.minutes} min</p>
        ${previous.length ? `<p class="muted">Pré-requisito · ${previous.map(item =>
          `<a href="${lessonLink(item)}">${esc(item.title)}</a>`).join(", ")}</p>` : ""}
        <h2>Antes de começar</h2><p>${esc(lesson.recall)}</p>
        ${lesson.sections.map(lessonSection).join("")}
        <h2>Exemplo resolvido</h2>
        ${lesson.example.environment ? `<p class="muted">${esc(lesson.example.environment)}</p>` : ""}
        ${codeBlock(lesson.example.code, lesson.example.language)}
        ${codeBlock(lesson.example.output, "Saída esperada")}
        ${traceTable(lesson.trace, lesson.traceLabel)}
        <h2>Inglês técnico</h2>
        <dl class="term-list">${Object.entries(lesson.terms).map(([term, meaning]) =>
          `<dt lang="en">${esc(term)}</dt><dd>${esc(meaning)}</dd>`).join("")}</dl>
      </section>
      <h2>Pratique</h2>
      ${lesson.exercises.map(exerciseForm).join("")}
      <section class="lesson-body">
        <h2>Revise de memória</h2><p>${esc(lesson.review)}</p>
        <h2>Referências</h2><ul>${lesson.references.map(reference =>
          `<li><a href="${esc(reference.url)}" target="_blank" rel="noopener noreferrer">${esc(reference.label)}</a></li>`).join("")}</ul>
        <p data-completion class="feedback" role="status">${completed ? "Aula concluída." : "Responda aos exercícios para marcar a aula como concluída."}</p>
        <div class="toolbar">
          <button type="button" class="button" data-complete="${esc(lesson.id)}"${completed ? " disabled" : ""}>${completed ? "Aula concluída" : "Concluir aula"}</button>
          ${next ? button(lessonLink(next), "Próxima aula", "button--plain", true)
            : button(routeTo("laboratorio", module.project), "Abrir miniprojeto", "button--plain", true)}
        </div>
      </section>
    </div>
    <aside class="reader-aside" aria-label="Aulas deste módulo">
      <section class="lesson-body"><h2>Neste módulo</h2>${lessonList(lessons, lesson.id)}</section>
    </aside>
  </div>`;
}

function practice(id) {
  const list = catalog.lessons.flatMap(lesson => lesson.exercises);
  const exercise = list.find(item => item.id === id);
  if (exercise) {
    const lesson = catalog.lessons.find(item => item.exercises.includes(exercise));
    return heading("Revisar exercício", lesson.title) + exerciseForm(exercise, 0) +
      section("Onde estudar", button(lessonLink(lesson), "Abrir aula", "button--plain"));
  }
  const latest = latestAttempts(state);
  const errors = list.filter(item => latest.get(item.id)?.correct === false);
  const published = catalog.tracks.filter(track => track.status === "publicado");
  const track = published.find(item => item.id === id);
  const visible = track ? catalog.lessons
    .filter(lesson => trackForLesson(lesson.id) === track).flatMap(lesson => lesson.exercises) : list;
  const filters = `<nav class="toolbar practice-filters" aria-label="Filtrar exercícios por trilha">
    ${[["", "Todas"], ...published.map(item => [item.id, item.title])].map(([key, label]) =>
      `<a class="button ${(track?.id ?? "") === key ? "" : "button--plain"}"
        href="${routeTo("praticar", key)}"${(track?.id ?? "") === key ? ' aria-current="page"' : ""}>${esc(label)}</a>`).join("")}
    </nav>`;
  const review = errors.length ? `<div class="grid">${errors.map(item => `<article class="card">
    <h3>${esc(item.skill)}</h3><p>${esc(item.prompt)}</p>
    ${button(routeTo("praticar", item.id), "Refazer exercício", "button--plain")}
  </article>`).join("")}</div>` : '<p class="muted">Sem erros pendentes. Os exercícios que pedirem revisão vão aparecer aqui.</p>';

  return heading("Praticar", "Refaça questões ou escolha uma habilidade para recuperar de memória.") +
    section("Para revisar", review) +
    section("Por habilidade", filters + `<div class="module"><ul class="lesson-list">${visible.map(item =>
      `<li><a class="lesson-link" href="${routeTo("praticar", item.id)}">
        ${icon("target")}<span>${esc(item.skill)}</span><span class="duration">${exerciseLabels[item.type]}</span>
      </a></li>`).join("")}</ul></div>`);
}

function projectCards(projects = catalog.projects) {
  return `<div class="grid">${projects.map(project => `<article class="card">
      <span class="card-symbol">${icon("code")}</span><h3>${esc(project.title)}</h3><p>${esc(project.summary)}</p>
      <span class="meta">${deviceLabels[project.device]} · ${project.minutes} min</span>
      ${button(routeTo("laboratorio", project.id), "Abrir projeto", "button--plain", true)}
    </article>`).join("")}</div>`;
}

function lab(id) {
  const project = catalog.projects.find(item => item.id === id);
  if (!project) return heading("Laboratório", "Aplique o que estudou em uma rotina de trabalho fictícia.") + projectCards();
  const done = state.projects.includes(id);
  const queued = state.pending.includes(id);
  const previous = project.prerequisites.map(lessonId => catalog.lessons.find(lesson => lesson.id === lessonId));
  return heading(project.title, project.summary) + `<div class="reader">
    <div class="reader-main">
      <section class="lesson-body">
        <p class="meta"><span class="badge">${deviceLabels[project.device]}</span> ${project.minutes} min</p>
        <p>${esc(project.environment)}</p>
        <h2>Seu desafio</h2><ol>${project.steps.map(step => `<li>${esc(step)}</li>`).join("")}</ol>
        <div class="toolbar">
          ${project.files.map(file => `<a class="button" href="./${esc(file.path)}" download>${esc(file.label)}</a>`).join("")}
          ${done ? "" : `<button type="button" class="button button--plain" data-pending="${esc(id)}" aria-pressed="${queued}">${queued ? "Retirar da lista do PC" : "Guardar para o PC"}</button>`}
        </div>
      </section>
      <section class="lesson-body">
        <h2>Confira suas saídas</h2>
        ${project.cases.map(test => codeBlock(test.output, test.label)).join("")}
        <details><summary>Ver solução de referência</summary>${codeBlock(project.reference.code, project.reference.language)}</details>
      </section>
      <form class="lesson-body" data-project="${esc(id)}">
        <h2>Critérios de entrega</h2>
        ${project.checklist.map(item =>
          `<label class="option"><input type="checkbox" required${done ? " checked disabled" : ""}><span>${esc(item)}</span></label>`).join("")}
        <div class="toolbar"><button type="submit" class="button"${done ? " disabled" : ""}>${done ? "Projeto concluído" : "Registrar projeto concluído"}</button></div>
      </form>
    </div>
    <aside class="reader-aside" aria-label="Aulas relacionadas">
      <section class="lesson-body"><h2>Revise antes</h2>${lessonList(previous)}</section>
    </aside>
  </div>`;
}

function progressPage() {
  const formatDate = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });
  const errors = [...latestAttempts(state).values()].filter(attempt => !attempt.correct);
  const exercises = new Map(catalog.lessons.flatMap(lesson => lesson.exercises.map(item => [item.id, item])));
  const history = [...state.attempts].sort((a, b) => b.at - a.at).slice(0, 12);
  return heading("Progresso", "Você pode retomar neste navegador ou baixar um backup para outro dispositivo.") +
    `<div class="grid">
      <div class="summary-card"><h3>Aulas concluídas</h3><p class="metric">${state.completed.length} / ${catalog.lessons.length}</p>
        <progress aria-label="Aulas concluídas" value="${state.completed.length}" max="${catalog.lessons.length}"></progress></div>
      <div class="summary-card"><h3>Questões para revisar</h3><p class="metric">${errors.length}</p>${button(routeTo("praticar"), "Ver prática", "button--plain")}</div>
      <div class="summary-card"><h3>Projetos concluídos</h3><p class="metric">${state.projects.length} / ${catalog.projects.length}</p>${button(routeTo("laboratorio"), "Ver laboratório", "button--plain")}</div>
    </div>` +
    section("Para praticar no PC", state.pending.length ? projectCards(catalog.projects.filter(p => state.pending.includes(p.id))) :
      '<p class="muted">Nenhuma prática guardada. Você pode guardar um projeto pelo Laboratório.</p>') +
    section("Últimas tentativas", history.length ? `<div class="module">${history.map(attempt =>
      `<p class="record"><strong>${esc(exercises.get(attempt.exercise).skill)}</strong> · ${attempt.correct ? "Acerto" : "Para revisar"}
       <span class="meta">${esc(formatDate.format(attempt.at))}</span></p>`).join("")}</div>` :
      '<p class="muted">O histórico começa quando você responder um exercício.</p>') +
    section("Backup", `<div class="lesson-body">
      <p>O arquivo guarda o progresso local. Ao importar, você escolhe juntar os dados ou substituir esta cópia.</p>
      <div class="toolbar">
        <button type="button" class="button button--plain" data-export>Exportar JSON</button>
        <button type="button" class="button button--plain" data-import>Importar JSON</button>
        <input type="file" accept="application/json,.json" data-import-file hidden>
      </div>
      <p data-backup-result class="feedback" role="status" hidden></p>
    </div>
    <dialog id="import-dialog">
      <form method="dialog">
        <h2>Importar progresso</h2>
        <p data-import-summary></p>
        <p>Ao juntar, a atividade atual e o tema deste navegador são preservados. Ao substituir, entra a cópia do arquivo.</p>
        <div class="toolbar">
          <button type="submit" value="merge" class="button">Juntar progresso</button>
          <button type="submit" value="replace" class="button button--plain">Substituir</button>
          <button type="submit" value="cancel" class="button button--subtle" autofocus>Cancelar</button>
        </div>
      </form>
    </dialog>`);
}

function render({ focus = false } = {}) {
  const parts = location.hash.slice(2).split("/");
  let [page = "", id = ""] = parts;
  try {
    if ((location.hash && !location.hash.startsWith("#/")) || parts.length > 2) page = "invalida";
    id = decodeURIComponent(id);
  } catch {
    page = "invalida";
  }
  const lesson = catalog.lessons.find(item => item.id === id);
  const guided = page === "aula" && !!lesson;
  document.body.classList.toggle("is-guide", guided);
  const navPage = ["aula", "material"].includes(page) ? "cursos" : page;
  const active = navigation.find(([key]) => key === navPage);
  nav.innerHTML = `<ul class="nav-list">${navigation.map(([key, label, symbol]) =>
    `<li><a class="nav-link" href="${routeTo(key)}"${key === navPage ? ' aria-current="page"' : ""}>
      ${icon(symbol)}<span>${label}</span></a></li>`).join("")}</ul>`;
  document.querySelector("#breadcrumb").textContent = lesson && page === "aula" ? `Cursos / ${trackForLesson(lesson.id).title}` : active?.[1] ?? "LearnUP";
  const pages = { "": home, cursos: courses, praticar: practice, laboratorio: lab, progresso: progressPage };
  if (guided) {
    if (state.lastLesson !== lesson.id) save({ ...state, lastLesson: lesson.id });
    main.innerHTML = guidePage(lesson);
  } else if (page === "material" && lesson) {
    if (state.lastLesson !== lesson.id) save({ ...state, lastLesson: lesson.id });
    main.innerHTML = lessonPage(lesson);
  } else if (Object.hasOwn(pages, page)) {
    main.innerHTML = pages[page](id);
  } else {
    main.innerHTML = heading("Página indisponível", "Use o catálogo para encontrar a aula ou o projeto.") +
      button(routeTo("cursos"), "Abrir cursos", "button--plain");
  }
  main.querySelectorAll(".order-list").forEach(updateOrderControls);
  document.title = main.querySelector("h1").textContent + " · LearnUP";
  if (focus) {
    main.focus({ preventScroll: true });
    window.scrollTo(0, 0);
  }
}

function formContext(form) {
  const lesson = catalog.lessons.find(item => item.exercises.some(exercise => exercise.id === form.dataset.exercise));
  return { lesson, exercise: lesson.exercises.find(item => item.id === form.dataset.exercise) };
}

function feedback(form, message, result = "") {
  const box = form.querySelector("[data-feedback]");
  box.textContent = message;
  box.dataset.result = result;
  box.hidden = false;
}

function updateGuideAnswer(form, correct) {
  const guide = form.closest(".guide");
  if (!guide) return;
  form.querySelector("[data-guide-previous]")?.setAttribute("hidden", "");
  form.querySelector("[data-choice-result]")?.removeAttribute("data-choice-result");
  const selected = form.querySelector('input[type="radio"]:checked')?.closest(".option");
  if (selected) selected.dataset.choiceResult = correct ? "correct" : "wrong";
  form.querySelector("[data-worked-answer]").hidden = false;
  guide.querySelector("[data-guide-defer]").hidden = correct;
  if (correct) {
    form.dataset.guideAnswered = "true";
    guide.querySelector("[data-guide-check]").hidden = true;
    const advance = guide.querySelector("[data-guide-advance]");
    advance.hidden = false;
    advance.focus();
  } else {
    form.querySelector("[data-feedback]").scrollIntoView({ block: "nearest" });
  }
}

function goGuide(lesson, step) {
  save(rememberLessonStep(state, lesson, step));
  render({ focus: true });
}

function finishGuide(lesson) {
  const attempts = lessonAttempts(state, lesson);
  const unfinished = lesson.exercises.find(exercise => !attempts.has(exercise.id));
  if (unfinished) {
    goGuide(lesson, "pratica-" + unfinished.id);
    return;
  }
  save({ ...state, completed: [...new Set([...state.completed, lesson.id])] });
  render({ focus: true });
}

function moveTile(button) {
  const form = button.closest("form");
  const assembly = form.querySelector("[data-assembly]");
  const bank = form.querySelector(".tile-bank");
  if (button.dataset.addLine) {
    const line = document.createElement("li");
    const remove = document.createElement("button");
    const text = button.querySelector("code").textContent;
    line.dataset.step = button.dataset.addLine;
    remove.className = "assembled-tile";
    remove.type = "button";
    remove.dataset.removeLine = line.dataset.step;
    remove.setAttribute("aria-label", "Retirar linha: " + text);
    const code = document.createElement("code");
    code.textContent = text;
    remove.append(code);
    line.append(remove);
    assembly.append(line);
    button.hidden = true;
    const next = bank.querySelector("button:not([hidden])") ?? main.querySelector("[data-guide-check]");
    next?.focus();
  } else {
    const original = [...bank.querySelectorAll("[data-add-line]")].find(item => item.dataset.addLine === button.dataset.removeLine);
    button.closest("li").remove();
    original.hidden = false;
    original.focus();
  }
  form.querySelector("[data-assembly-empty]").hidden = assembly.children.length > 0;
  form.querySelector("[data-bank-empty]").hidden = !!bank.querySelector("button:not([hidden])");
  const feedbackBox = form.querySelector("[data-feedback]");
  if (!feedbackBox.dataset.result) feedbackBox.hidden = true;
  form.querySelector("[data-order-status]").textContent = `Linhas montadas: ${assembly.children.length}.`;
}

main.addEventListener("submit", event => {
  const form = event.target;
  if (form.matches("[data-exercise]")) {
    event.preventDefault();
    const { lesson, exercise } = formContext(form);
    if (form.dataset.guideAnswered === "true") return;
    if (exercise.type === "fields") {
      const checks = gradeFields(exercise, new FormData(form));
      const matches = checks.filter(check => check.correct).length;
      const correct = matches === checks.length;
      for (const [index, check] of checks.entries()) {
        const box = form.querySelectorAll("[data-field-result]")[index];
        const input = form.elements.namedItem("field-" + check.id);
        input.setAttribute("aria-invalid", String(!check.correct));
        box.textContent = (check.correct ? "Correto. " : "Confira. ") + check.message;
        box.dataset.result = check.correct ? "correct" : "wrong";
        box.hidden = false;
      }
      form.querySelector("[data-worked-answer]").hidden = false;
      save(addAttempt(state, lesson, exercise, correct));
      feedback(form, correct ? "Todas as etapas corretas." :
        `Etapas corretas: ${matches} de ${checks.length}. Revise os campos destacados e tente de novo.`, correct ? "correct" : "wrong");
      updateGuideAnswer(form, correct);
      return;
    }
    const response = exercise.type === "order" ? [...form.querySelectorAll("[data-step]")].map(item => item.dataset.step)
      : new FormData(form).get("answer");
    if (exercise.type === "order" && form.hasAttribute("data-guide-exercise") && response.length < exercise.answer.length) {
      feedback(form, "Adicione todas as linhas antes de conferir.");
      return;
    }
    if (typeof response === "string" && !response.trim()) {
      feedback(form, "Digite uma resposta para conferir.");
      return;
    }
    const correct = grade(exercise, response);
    const alternative = exercise.options?.find(option => option.id === response)?.feedback;
    const message = correct ? "Correto. " + exercise.explanation
      : "Revise e tente novamente. " + (alternative ?? (form.hasAttribute("data-guide-exercise") ? exercise.hint : exercise.explanation));
    save(addAttempt(state, lesson, exercise, correct));
    feedback(form, message, correct ? "correct" : "wrong");
    updateGuideAnswer(form, correct);
  }
  if (form.matches("[data-project]")) {
    event.preventDefault();
    const id = form.dataset.project;
    save({ ...state, projects: [...new Set([...state.projects, id])], pending: state.pending.filter(item => item !== id) },
      "Projeto concluído e registrado.");
    render();
    const heading = main.querySelector("[data-project] h2");
    heading.tabIndex = -1;
    heading.focus();
  }
});

function updateOrderControls(list) {
  for (const item of list.children) {
    item.querySelector('[data-move="-1"]').disabled = !item.previousElementSibling;
    item.querySelector('[data-move="1"]').disabled = !item.nextElementSibling;
  }
}

function moveStep(button) {
  const item = button.closest("[data-step]");
  const up = button.dataset.move === "-1";
  const sibling = up ? item.previousElementSibling : item.nextElementSibling;
  if (!sibling) return;
  if (up) sibling.before(item);
  else sibling.after(item);
  const position = [...item.parentElement.children].indexOf(item) + 1;
  item.closest("form").querySelector("[data-order-status]").textContent = `Linha movida para a posição ${position}.`;
  updateOrderControls(item.parentElement);
  const focusTarget = button.disabled ? item.querySelector("button:not(:disabled)") : button;
  focusTarget?.focus();
}

function completeLesson(button) {
  const lesson = catalog.lessons.find(item => item.id === button.dataset.complete);
  const attempts = lessonAttempts(state, lesson);
  const banner = main.querySelector("[data-completion]");
  const remaining = lesson.exercises.filter(item => !attempts.has(item.id)).length;
  if (remaining) {
    banner.textContent = `Falta responder ${remaining} ${remaining === 1 ? "exercício" : "exercícios"} desta aula.`;
    banner.dataset.result = "wrong";
    return;
  }
  save({ ...state, completed: [...new Set([...state.completed, lesson.id])] });
  banner.textContent = "Aula concluída. Seu resultado está em Progresso.";
  banner.dataset.result = "correct";
  button.textContent = "Aula concluída";
  button.disabled = true;
  const current = main.querySelector('.reader-aside [aria-current="true"]');
  current.querySelector(".icon").outerHTML = icon("check");
}

function downloadBackup() {
  const url = URL.createObjectURL(new Blob([JSON.stringify(state, null, 2)], { type: "application/json" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = "learnup-progresso.json";
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

async function copyCode(button) {
  const code = button.closest(".code-block").querySelector("code");
  try {
    await navigator.clipboard.writeText(code.textContent);
    button.textContent = "Copiado";
  } catch {
    const selection = window.getSelection();
    const range = document.createRange();
    range.selectNodeContents(code);
    selection.removeAllRanges();
    selection.addRange(range);
    button.textContent = "Texto selecionado";
  }
}

main.addEventListener("click", async event => {
  const control = event.target.closest("button");
  if (!control) return;
  if (control.hasAttribute("data-guide-step") || control.hasAttribute("data-guide-finish")) {
    const lessonId = control.closest("[data-guide-lesson]").dataset.guideLesson;
    const lesson = catalog.lessons.find(item => item.id === lessonId);
    if (control.hasAttribute("data-guide-finish")) finishGuide(lesson);
    else goGuide(lesson, control.dataset.guideStep);
    return;
  }
  if (control.hasAttribute("data-trace-next") || control.hasAttribute("data-trace-reset")) {
    const panel = control.closest("[data-trace-index]");
    const lesson = catalog.lessons.find(item => item.id === panel.closest(".guide").dataset.guideLesson);
    const index = control.hasAttribute("data-trace-reset") ? 0 : Number(panel.dataset.traceIndex) + 1;
    updateTrace(panel, lesson, index);
    return;
  }
  if (control.hasAttribute("data-add-line") || control.hasAttribute("data-remove-line")) moveTile(control);
  if (control.hasAttribute("data-answer-token")) {
    const form = control.closest("form");
    form.elements.answer.value = control.dataset.answerToken;
    form.querySelectorAll("[data-answer-token]").forEach(tile => tile.setAttribute("aria-pressed", String(tile === control)));
  }
  if (control.hasAttribute("data-copy")) await copyCode(control);
  if (control.hasAttribute("data-move")) moveStep(control);
  if (control.hasAttribute("data-hint")) {
    const form = control.closest("form");
    const hint = formContext(form).exercise.hint;
    const panel = form.querySelector("[data-guide-hint]");
    if (panel) {
      panel.textContent = hint;
      panel.hidden = !panel.hidden;
      control.setAttribute("aria-expanded", String(!panel.hidden));
      control.textContent = panel.hidden ? "Ver pista" : "Ocultar pista";
    } else {
      feedback(form, "Pista · " + hint);
    }
  }
  if (control.hasAttribute("data-complete")) completeLesson(control);
  if (control.hasAttribute("data-pending")) {
    const id = control.dataset.pending;
    const queued = !state.pending.includes(id);
    save({ ...state, pending: queued ? [...state.pending, id] : state.pending.filter(item => item !== id) },
      queued ? "Prática guardada para o PC. Você pode retomá-la em Progresso." : "Prática retirada da lista do PC.");
    control.textContent = queued ? "Retirar da lista do PC" : "Guardar para o PC";
    control.setAttribute("aria-pressed", String(queued));
  }
  if (control.hasAttribute("data-export")) downloadBackup();
  if (control.hasAttribute("data-import")) main.querySelector("[data-import-file]").click();
});

main.addEventListener("change", async event => {
  const picker = event.target;
  if (!picker.matches("[data-import-file]") || !picker.files?.length) return;
  const file = picker.files[0];
  const result = main.querySelector("[data-backup-result]");
  const dialog = main.querySelector("#import-dialog");
  picker.value = "";
  result.hidden = true;
  try {
    if (file.size > 1_000_000) throw new Error("O arquivo ultrapassa o limite de 1 MB.");
    const incoming = validateState(JSON.parse(await file.text()), catalog);
    if (!dialog.isConnected || dialog.open) return;
    dialog.querySelector("[data-import-summary]").textContent =
      `Arquivo validado com ${incoming.completed.length} aulas concluídas e ${incoming.attempts.length} tentativas.`;
    dialog.returnValue = "cancel";
    dialog.addEventListener("close", () => {
      try {
        if (dialog.returnValue === "cancel") return;
        const next = dialog.returnValue === "merge" ? mergeStates(state, incoming) : incoming;
        localReadFailed = false;
        save(next, "Progresso importado.");
        setTheme();
        render();
        main.querySelector("[data-import]").focus();
      } catch (error) {
        result.textContent = error.message;
        result.dataset.result = "wrong";
        result.hidden = false;
      }
    }, { once: true });
    dialog.showModal();
  } catch (error) {
    result.textContent = error instanceof SyntaxError ? "O arquivo não contém JSON válido." : error.message;
    result.dataset.result = "wrong";
    result.hidden = false;
  }
});

themeButton.addEventListener("click", () => {
  save({ ...state, theme: state.theme === "dark" ? "light" : "dark" });
  setTheme();
});

document.querySelector(".skip-link").addEventListener("click", event => {
  event.preventDefault();
  main.focus();
  main.scrollIntoView();
});

async function loadJson(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error("Falha ao carregar o currículo.");
  return response.json();
}

async function start() {
  setTheme();
  try {
    const indexUrl = new URL("../../data/curriculum.json", import.meta.url);
    const index = await loadJson(indexUrl);
    const modules = await Promise.all(index.tracks.flatMap(track => track.modules)
      .map(module => loadJson(new URL(module.source, indexUrl))));
    catalog = {
      ...index,
      lessons: modules.flatMap(module => module.lessons),
      projects: modules.flatMap(module => module.projects)
    };
  } catch {
    main.innerHTML = heading("As trilhas não carregaram", "Confira a conexão e tente novamente.") +
      '<button type="button" class="button" id="retry">Tentar novamente</button>';
    document.querySelector("#retry").addEventListener("click", start, { once: true });
    return;
  }
  try {
    const stored = localStorage.getItem(storageKey);
    if (stored) state = validateState(JSON.parse(stored), catalog);
  } catch {
    localReadFailed = true;
    tell("Não foi possível ler o progresso local. Você pode restaurar um backup em Progresso.");
  }
  setTheme();
  render();
  window.addEventListener("hashchange", () => render({ focus: true }));
}

start();
