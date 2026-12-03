package com.template.model.enums;

/**
 * 挑戰狀態
 *
 * 📝 對應 challenges.status（資料庫存小寫：'in_progress' / 'paused' / 'finished' / 'abandoned'）
 */
public enum ChallengeStatus {
    IN_PROGRESS("in_progress", "作答中"),
    PAUSED("paused", "已暫停"),
    FINISHED("finished", "已完成"),
    ABANDONED("abandoned", "已放棄");

    private final String dbValue;
    private final String displayName;

    ChallengeStatus(String dbValue, String displayName) {
        this.dbValue = dbValue;
        this.displayName = displayName;
    }

    /** 存進資料庫用的字串 */
    public String getDbValue() { return dbValue; }
    public String getDisplayName() { return displayName; }

    /** 是否還沒結束（可以繼續作答） */
    public boolean isUnfinished() {
        return this == IN_PROGRESS || this == PAUSED;
    }

    /** 從資料庫字串轉換 */
    public static ChallengeStatus fromDb(String s) {
        for (ChallengeStatus st : values()) {
            if (st.dbValue.equalsIgnoreCase(s)) return st;
        }
        throw new IllegalArgumentException("未知的挑戰狀態: " + s);
    }
}
