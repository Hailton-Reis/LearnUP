package br.com.learnup

internal data class ModuleActivity(val id: String, val title: String)

internal data class AttemptResult(
    val id: String,
    val moduleId: String,
    val title: String,
    val score: Int,
    val total: Int,
    val timestamp: Long,
    val answers: List<StudyReview.Answer>,
)

internal data class ProgressSnapshot(
    val modules: List<ModuleActivity>,
    val history: List<AttemptResult>,
) {
    private val currentIds = modules.mapTo(HashSet(), ModuleActivity::id)
    val latest = history.distinctBy(AttemptResult::moduleId).filter { it.moduleId in currentIds }
    val pending = latest.filter { it.score < it.total }

    fun hasModule(id: String) = id in currentIds

    companion object {
        fun read(store: StudyStore): ProgressSnapshot {
            val lessons = store.lessons().associateBy { it.getString("id") }

            val modules = lessons.map { (id, lesson) -> ModuleActivity(id, lesson.getString("title")) }
            val history = store.attempts().map { attempt ->
                val module = attempt.getString("lesson")
                AttemptResult(
                    id = attempt.getString("id"),
                    moduleId = module,
                    title = attempt.getString("title"),
                    score = attempt.getInt("score"),
                    total = attempt.getInt("total"),
                    timestamp = attempt.getLong("at"),
                    answers = StudyReview.answers(attempt, lessons[module]),
                )
            }
            return ProgressSnapshot(modules, history)
        }
    }
}
