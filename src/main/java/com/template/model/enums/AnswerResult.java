package com.template.model.enums;

/**
 * 單題作答結果
 *
 * 📝 對應 challenge_answers.result（'correct' / 'wrong' / 'skipped'；NULL = 還沒作答）
 */
public enum AnswerResult {
    CORRECT("correct", "✅ 答對"),
    WRONG("wrong", "❌ 答錯"),
    SKIPPED("skipped", "⏭️ 跳過");

    private final String dbValue;
    private final String displayName;

    AnswerResult(String dbValue, String displayName) {
        this.dbValue = dbValue;
        this.displayName = displayName;
    }

    public String getDbValue() { return dbValue; }
    public String getDisplayName() { return displayName; }

    /** 從資料庫字串轉換；NULL 回傳 null（代表還沒作答） */
    public static AnswerResult fromDb(String s) {
        if (s == null) return null;
        for (AnswerResult r : values()) {
            if (r.dbValue.equalsIgnoreCase(s)) return r;
        }
        throw new IllegalArgumentException("未知的作答結果: " + s);
    }
}
