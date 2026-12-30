import { readFileSync } from "node:fs";
import { deepEqual, equal } from "node:assert/strict";
import { test } from "node:test";
const source = readFileSync(new URL("../web/assets/js/study.js", import.meta.url));
const { emptyState, grade, gradeFields, lessonSteps, mergeStates, rememberLessonStep, resumeLessonStep, validateState } = await import("data:text/javascript;base64," + source.toString("base64"));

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
    version: 1, theme: "light", completed: [], projects: [],
    lastLesson: "entrada-regra-saida",
    pending: ["conferencia-de-pedidos"],
    attempts: [{
      id: "9f66b454-1d20-4e76-ae68-4c45f549cb5a",
      exercise: "a01-modelo", version: 1, correct: true, at: 1760000000000
    }]
  };
  deepEqual(validateState(previous, catalog), { ...previous, lessonPosition: {} });
});

test("uma aula conserva o ponto de retomada ao exportar e combinar backups", () => {
  const lesson = catalog.lessons.find(item => item.id === "primeiro-programa");
  const older = rememberLessonStep(emptyState(), lesson, "conceito-2", 1000);
  const newer = rememberLessonStep(emptyState(), lesson, "pratica-a01-print", 2000);
  const imported = validateState(JSON.parse(JSON.stringify(newer)), catalog);
  equal(resumeLessonStep(mergeStates(older, imported), lesson), "pratica-a01-print");
  equal(resumeLessonStep(mergeStates(imported, older), lesson), "pratica-a01-print");
  equal(resumeLessonStep(newer, { ...lesson, version: 2 }), "inicio");
});

test("as sequências guiadas cobrem cada conceito e desafio do catálogo", () => {
  for (const lesson of catalog.lessons) {
    const steps = lessonSteps(lesson);
    equal(steps[0].type, "intro");
    equal(steps.at(-1).type, "recap");
    equal(new Set(steps.map(step => step.id)).size, steps.length);
    deepEqual(steps.filter(step => step.type === "challenge").map(step => step.value.id).sort(),
      lesson.exercises.map(exercise => exercise.id).sort());
  }
});
