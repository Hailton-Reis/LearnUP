"use strict";

const parentOrigin = new URL(location.href).origin;
const channel = "learnup-python";
const runtimeUrl = "https://cdn.jsdelivr.net/pyodide/v314.0.8/full/";
let worker;

function workerMain(indexURL) {
  let runtime;
  const maxOutput = 8_000;

  function collector() {
    const decoder = new TextDecoder();
    const parts = [];
    let captured = 0;
    let truncated = false;
    return {
      write(buffer) {
        const remaining = maxOutput - captured;
        if (remaining > 0) {
          const slice = buffer.subarray(0, remaining);
          parts.push(decoder.decode(slice, { stream: true }));
          captured += slice.length;
        }
        truncated ||= buffer.length > remaining;
        return buffer.length;
      },
      text() {
        return parts.join("") + decoder.decode() + (truncated ? "\n[Saída limitada]" : "");
      }
    };
  }

  self.onmessage = async event => {
    const { id, source, cases } = event.data;
    try {
      if (!runtime) {
        importScripts(indexURL + "pyodide.js");
        runtime = await loadPyodide({ indexURL });
        runtime.setStdin({ stdin: () => null });
      }
      self.postMessage({ id, type: "running" });
      const results = [];
      for (const test of cases) {
        const stdout = collector();
        const stderr = collector();
        runtime.setStdout({ write: stdout.write });
        runtime.setStderr({ write: stderr.write });
        const globals = runtime.toPy(test.inputs);
        let error = "";
        try {
          const result = await runtime.runPythonAsync(source, { globals, filename: "learnup.py" });
          if (result instanceof runtime.ffi.PyProxy) result.destroy();
        } catch (failure) {
          error = String(failure.message ?? failure).slice(0, maxOutput);
        } finally {
          globals.destroy();
        }
        results.push({ output: stdout.text(), diagnostics: stderr.text(), error });
      }
      self.postMessage({ id, type: "result", results });
    } catch {
      runtime = undefined;
      self.postMessage({ id, type: "unavailable" });
    }
  };
}

function send(message) {
  parent.postMessage({ channel, ...message }, parentOrigin);
}

function resetWorker() {
  worker?.terminate();
  worker = undefined;
}

window.addEventListener("message", event => {
  const request = event.data;
  if (event.source !== parent || event.origin !== parentOrigin || request?.channel !== channel) return;
  if (request.type === "stop") {
    resetWorker();
    return;
  }
  if (request.type !== "run") return;
  try {
    if (!worker) {
      const url = URL.createObjectURL(new Blob(
        ["(", workerMain.toString(), ")(", JSON.stringify(runtimeUrl), ")"],
        { type: "text/javascript" }
      ));
      try {
        worker = new Worker(url, { name: "learnup-python" });
      } finally {
        URL.revokeObjectURL(url);
      }
    }
    worker.onmessage = message => send(message.data);
    worker.onerror = () => {
      resetWorker();
      send({ id: request.id, type: "unavailable" });
    };
    worker.postMessage({ id: request.id, source: request.source, cases: request.cases });
  } catch {
    resetWorker();
    send({ id: request.id, type: "unavailable" });
  }
});
send({ type: "frame-ready" });
