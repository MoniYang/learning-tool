package com.template.model.enums;

/**
 * 挑戰題型
 *
 * 📝 對應 challenges.mode（'basic' / 'advanced'）
 *    - BASIC：題目秀「單字＋讀音」，選中文意思
 *    - ADVANCED：題目只秀「讀音」，選中文意思（看不到漢字，沒辦法靠中文猜）
 */
public enum ChallengeMode {
    BASIC("basic", "基本", "看單字選意思"),
    ADVANCED("advanced", "進階", "只看讀音選意思，不給漢字");

    private final String dbValue;
    private final String displayName;
    private final String description;

    ChallengeMode(String dbValue, String displayName, String description) {
        this.dbValue = dbValue;
        this.displayName = displayName;
        this.description = description;
    }

    public String getDbValue() { return dbValue; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }

    /** 從資料庫字串轉換（不認得的值當作基本模式） */
    public static ChallengeMode fromDb(String s) {
        for (ChallengeMode m : values()) {
            if (m.dbValue.equalsIgnoreCase(s)) return m;
        }
        return BASIC;
    }
}
