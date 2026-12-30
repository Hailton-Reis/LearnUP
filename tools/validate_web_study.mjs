import { readFileSync } from "node:fs";
import { deepEqual, equal } from "node:assert/strict";
import { test } from "node:test";
const source = readFileSync(new URL("../web/assets/js/study.js", import.meta.url));
const { emptyState, grade, gradeFields, validateState } = await import("data:text/javascript;base64," + source.toString("base64"));

const read = file => JSON.parse(readFileSync(new URL("../web/data/" + file, import.meta.url), "utf8"));
const modules = read("curriculum.json").tracks.flatMap(track => track.modules).map(module => read(module.source));
const catalog = { lessons: modules.flatMap(module => module.lessons), projects: modules.flatMap(module => module.projects) };
const exercises = new Map(catalog.lessons.flatMap(lesson => lesson.exercises.map(exercise => [exercise.id, exercise])));

test("uma análise mantém zeros da chave e identifica etapas corretas separadamente", () => {
  const exercise = exercises.get("a03-linha-vazia");
  const response = new FormData();
  response.set("field-pedido", "87");
  response.set("field-status", "REVISAO");
  response.set("field-ausente", "true");
  deepEqual(gradeFields(exercise, response).map(item => [item.id, item.correct]), [
    ["pedido", false], ["status", true], ["ausente", true]
  ]);
  response.set("field-pedido", "000087");
  equal(gradeFields(exercise, response).every(item => item.correct), true);
});

test("ordenações independentes são aceitas, mas etapas em falta não", () => {
  const exercise = exercises.get("a03-montar-ordem");
  equal(grade(exercise, ["partes", "status", "pedido", "saida"]), true);
  equal(grade(exercise, ["partes", "pedido", "status", "saida"]), true);
  equal(grade(exercise, ["partes", "pedido", "saida", "saida"]), false);
});

test("o catálogo ampliado mantém a leitura de um backup da primeira publicação", () => {
  const previous = {
    ...emptyState(),
    lastLesson: "entrada-regra-saida",
    pending: ["conferencia-de-pedidos"],
    attempts: [{
      id: "9f66b454-1d20-4e76-ae68-4c45f549cb5a",
      exercise: "a01-modelo", version: 1, correct: true, at: 1760000000000
    }]
  };
  deepEqual(validateState(previous, catalog), previous);
});
