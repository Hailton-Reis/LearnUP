package br.com.learnup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class StudyReview {
    record Answer(String question, String selected, String expected, String explanation, boolean correct) {}

    static List<Answer> answers(JSONObject attempt, JSONObject lesson) {
        JSONArray selected = attempt.optJSONArray("answers");
        JSONArray questions = attempt.optJSONArray("questions");
        boolean legacy = questions == null;
        if (legacy && lesson != null) questions = lesson.optJSONArray("questions");
        if (selected == null || questions == null || selected.length() != attempt.optInt("total")
            || selected.length() != questions.length()) return java.util.Collections.emptyList();

        List<Answer> details = new ArrayList<>();
        int score = 0;
        for (int i = 0; i < selected.length(); i++) {
            JSONObject question = questions.optJSONObject(i);
            if (question == null) return java.util.Collections.emptyList();
            JSONArray options = question.optJSONArray("options");
            int pick = selected.optInt(i, -1);
            int expected = question.optInt("answer", -1);
            if (options == null || pick < 0 || expected < 0
                || pick >= options.length() || expected >= options.length()) return java.util.Collections.emptyList();
            boolean correct = pick == expected;
            if (correct) score++;
            details.add(new Answer(question.optString("prompt"), options.optString(pick),
                options.optString(expected), question.optString("explanation"), correct));
        }
        // Older attempts did not copy the questions. Skip details if the available
        // questions cannot account for the recorded result.
        return score == attempt.optInt("score", -1) ? details : java.util.Collections.emptyList();
    }

    private StudyReview() {}
}
