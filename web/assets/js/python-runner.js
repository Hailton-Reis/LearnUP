const channel = "learnup-python";

export function createPythonRunner(mount, onPhase) {
  let frameReady = false;
  let active;
  let requestNumber = 0;
  let timer;
  const frame = document.createElement("iframe");
  frame.title = "Ambiente isolado de Python";
  frame.hidden = true;
  frame.setAttribute("sandbox", "allow-scripts");

  function send(message) {
    frame.contentWindow.postMessage({ channel, ...message }, "*");
  }

  function settle(error, results) {
    if (!active) return;
    const { resolve, reject } = active;
    active = null;
    clearTimeout(timer);
    if (error) reject(new Error(error));
    else resolve(results);
  }

  function stop(reason = "Execução interrompida.") {
    if (!active) return;
    if (frameReady) send({ type: "stop" });
    settle(reason);
  }

  function receive(event) {
    const response = event.data;
    if (event.source !== frame.contentWindow || event.origin !== "null" || response?.channel !== channel) return;
    if (response.type === "frame-ready") {
      frameReady = true;
      if (active) send(active.request);
      return;
    }
    if (!active || response.id !== active.request.id) return;
    switch (response.type) {
      case "running":
        clearTimeout(timer);
        onPhase("Executando o código…");
        timer = setTimeout(() => stop("A execução passou de 8 segundos. Confira se o código tem um laço sem saída."), 8000);
        break;
      case "result":
        if (Array.isArray(response.results) && response.results.length === active.request.cases.length) {
          settle(null, response.results);
        } else {
          stop("O resultado recebido não é válido.");
        }
        break;
      case "unavailable":
        stop("Não foi possível iniciar o Python. Confira a conexão e tente novamente.");
        break;
    }
  }

  window.addEventListener("message", receive);
  frame.src = new URL("../runtime/python.html", import.meta.url);
  mount.append(frame);

  return {
    run(source, cases) {
      if (active) return Promise.reject(new Error("Já há uma execução em andamento."));
      return new Promise((resolve, reject) => {
        const request = { type: "run", id: ++requestNumber, source, cases };
        active = { request, resolve, reject };
        onPhase("Preparando o Python. A primeira execução pode demorar um pouco.");
        timer = setTimeout(() => stop("O Python demorou para iniciar. Confira a conexão e tente novamente."), 45_000);
        if (frameReady) send(request);
      });
    },
    stop,
    dispose() {
      stop();
      window.removeEventListener("message", receive);
      frame.remove();
    }
  };
}
