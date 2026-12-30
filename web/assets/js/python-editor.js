import { createPythonRunner } from "./python-runner.js";

const limit = 12000;
const encode = value => String(value).replace(/[&<>"']/g, character =>
  ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[character]);
const labUrl = id => "#/python" + (id ? "/" + encodeURIComponent(id) : "");

export function pythonWorkspace(id, catalog) {
  const challenges = catalog.pythonChallenges;
  const challenge = challenges.find(item => item.id === id);
  const lesson = catalog.lessons.find(item => item.id === id && item.example.language === "Python");
  return {
    id: challenge?.id ?? lesson?.id ?? "livre",
    title: challenge?.title ?? lesson?.title ?? "Python no navegador",
    source: challenge?.starter ?? lesson?.example.code ??
      'quantidade = 3\npreco_centavos = 1290\ntotal = quantidade * preco_centavos\nprint(f"Total: {total} centavos")\n',
    prompt: challenge?.prompt ?? (lesson
      ? "Edite o exemplo da aula, execute e compare a saída com o que você esperava."
      : "Escreva Python, execute o código e acompanhe a saída. Experimente mudar a quantidade do exemplo."),
    back: lesson ? "#/aula/" + encodeURIComponent(lesson.id) : "#/laboratorio",
    challenge,
    challenges
  };
}

export function pythonEditorPage(workspace) {
  const { id, title, prompt, challenge, challenges, back } = workspace;
  const tabs = [["livre", "Espaço livre"], ...challenges.map(item => [item.id, item.title])];
  return `<div class="python-lab">
    <header class="page-heading">
      <a class="python-back" href="${back}">${back.startsWith("#/aula/") ? "← Voltar à aula" : "← Laboratório"}</a>
      <h1>${encode(title)}</h1>
      <p>${encode(prompt)}</p>
    </header>
    <nav class="python-tabs toolbar" aria-label="Práticas de Python">
      ${tabs.map(([key, label]) => `<a class="button ${id === key ? "" : "button--plain"}" href="${labUrl(key === "livre" ? "" : key)}"
        ${key === id ? 'aria-current="page"' : ""}>${encode(label)}</a>`).join("")}
    </nav>
    <div class="python-columns">
      <section class="python-panel python-code" aria-labelledby="python-code-label">
        <header><label id="python-code-label" for="python-source">Código Python</label>
          <button class="button button--subtle python-reset" data-python-reset type="button">Restaurar exemplo</button></header>
        <textarea id="python-source" aria-describedby="python-help" autocapitalize="off" autocomplete="off"
          autocorrect="off" spellcheck="false" maxlength="${limit}" wrap="soft"></textarea>
        <div class="python-actions toolbar">
          <button class="button" data-python-run type="button">Executar</button>
          ${challenge ? '<button class="button button--plain" data-python-test type="button">Testar os 3 casos</button>' : ""}
          <button class="button button--plain" data-python-stop type="button" disabled>Parar</button>
          <button class="button button--subtle python-download" data-python-download type="button">Baixar .py</button>
        </div>
      </section>
      <section class="python-panel python-output" aria-label="Saída da execução">
        <header><h2>Saída</h2></header>
        <p class="python-status muted" role="status" data-python-status>Execute para ver o que o código imprime.</p>
        <pre data-python-output tabindex="0" aria-label="Saída do programa" hidden></pre>
        <div class="python-cases" data-python-cases></div>
      </section>
    </div>
    <p class="python-help muted" id="python-help">A primeira execução carrega o Python. Use <kbd>Ctrl</kbd> + <kbd>Enter</kbd> para executar pelo teclado. Baixe o arquivo .py para executar em um PC com Python instalado.</p>
    ${challenge ? `<section class="lesson-body python-task">
      <h2>Casos de teste</h2>
      <p>O laboratório fornece as variáveis abaixo antes de cada execução. O mesmo código é avaliado com entradas diferentes.</p>
      <ul>${challenge.cases.map(test => `<li><strong>${encode(test.label)}.</strong>
        <code>${encode(formatInputs(test.inputs))}</code> → <code>${encode(test.expected)}</code>
      </li>`).join("")}</ul>
      <details><summary>Ver solução de referência</summary><pre><code>${encode(challenge.solution)}</code></pre></details>
    </section>` : ""}
  </div>`;
}

function formatInputs(inputs) {
  return Object.entries(inputs).map(([name, value]) => `${name} = ${JSON.stringify(value)}`).join(", ");
}

function combinedOutput(result) {
  return [result.output.replace(/\n$/, ""), result.diagnostics.replace(/\n$/, ""), result.error].filter(Boolean).join("\n");
}

function normalize(text) {
  return text.replace(/\r\n/g, "\n").trimEnd();
}

function showCases(target, cases, results) {
  let passed = 0;
  for (const [index, result] of results.entries()) {
    const expected = cases[index].expected;
    const correct = !result.error && normalize(result.output) === normalize(expected);
    if (correct) passed++;
    const row = document.createElement("details");
    row.className = correct ? "python-case passed" : "python-case failed";
    row.open = !correct;
    const title = document.createElement("summary");
    title.textContent = `${cases[index].label} · ${correct ? "Acertou" : "Revise"}`;
    const actual = document.createElement("pre");
    actual.textContent = `Esperado: ${expected}\nObtido: ${combinedOutput(result) || "(sem saída)"}`;
    row.append(title, actual);
    target.append(row);
  }
  return passed;
}

function downloadProgram(workspace, source) {
  const firstCase = workspace.challenge?.cases[0].inputs;
  const assignments = firstCase ? Object.entries(firstCase).map(([name, value]) => {
    const literal = value === null ? "None" : typeof value === "boolean" ? (value ? "True" : "False") : JSON.stringify(value);
    return `${name} = ${literal}`;
  }).join("\n") : "";
  const body = assignments ? `# Entradas do primeiro caso de teste\n${assignments}\n\n${source}` : source;
  const url = URL.createObjectURL(new Blob([body], { type: "text/x-python;charset=utf-8" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `learnup-${workspace.id}.py`;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function mountPythonEditor(root, workspace) {
  const editor = root.querySelector("#python-source");
  const runButton = root.querySelector("[data-python-run]");
  const testButton = root.querySelector("[data-python-test]");
  const stopButton = root.querySelector("[data-python-stop]");
  const resetButton = root.querySelector("[data-python-reset]");
  const status = root.querySelector("[data-python-status]");
  const output = root.querySelector("[data-python-output]");
  const comparisons = root.querySelector("[data-python-cases]");
  const draftKey = "learnup:python-draft:" + workspace.id;
  let runner;
  let running = false;
  let disposed = false;

  try {
    editor.value = sessionStorage.getItem(draftKey) ?? workspace.source;
  } catch {
    editor.value = workspace.source;
  }

  function saveDraft() {
    try {
      sessionStorage.setItem(draftKey, editor.value);
    } catch {
      // The current tab remains usable when storage is unavailable.
    }
  }

  function busy(value) {
    running = value;
    runButton.disabled = value;
    if (testButton) testButton.disabled = value;
    resetButton.disabled = value;
    stopButton.disabled = !value;
  }

  async function run(testMode) {
    if (running) return;
    const source = editor.value;
    if (!source.trim()) {
      status.textContent = "Digite alguma instrução Python para executar.";
      editor.focus();
      return;
    }
    if (source.length > limit) {
      status.textContent = "Reduza o código para até 12 mil caracteres.";
      return;
    }

    output.hidden = true;
    comparisons.replaceChildren();
    busy(true);
    const cases = testMode ? workspace.challenge.cases
      : [{ inputs: workspace.challenge?.cases[0].inputs ?? {} }];

    try {
      runner ??= createPythonRunner(root, phase => { status.textContent = phase; });
      const results = await runner.run(source, cases);
      if (disposed) return;
      if (testMode) {
        const passed = showCases(comparisons, cases, results);
        status.textContent = `Você passou em ${passed} de ${cases.length} casos.`;
      } else {
        const result = results[0];
        status.textContent = result.error ? "O Python encontrou um erro no código." : "Execução concluída.";
        output.textContent = combinedOutput(result) || "Seu programa terminou sem imprimir nada.";
        output.hidden = false;
      }
    } catch (error) {
      if (!disposed) status.textContent = error.message;
    } finally {
      if (!disposed) {
        busy(false);
        if (matchMedia("(max-width: 800px)").matches) status.scrollIntoView({ block: "nearest" });
      }
    }
  }

  editor.addEventListener("input", saveDraft);
  editor.addEventListener("keydown", event => {
    if ((event.ctrlKey || event.metaKey) && event.key === "Enter") {
      event.preventDefault();
      run(false);
    }
  });
  runButton.addEventListener("click", () => run(false));
  testButton?.addEventListener("click", () => run(true));
  stopButton.addEventListener("click", () => runner?.stop());
  root.querySelector("[data-python-download]").addEventListener("click", () => downloadProgram(workspace, editor.value));
  resetButton.addEventListener("click", () => {
    editor.value = workspace.source;
    saveDraft();
    status.textContent = "Exemplo restaurado.";
    output.hidden = true;
    comparisons.replaceChildren();
    editor.focus();
  });

  return () => {
    disposed = true;
    runner?.dispose();
  };
}
