package com.template.model.enums;

/**
 * JLPT 等級列舉
 *
 * 📝 對應 vocab.level / challenges.level 欄位（資料庫存 'N5'〜'N1'）
 * 📝 順序由簡單到難：N5 → N1；每個等級的單字來自 data/vocab/n5.csv 〜 n1.csv
 */
public enum Level {
    N5("N5 入門"),
    N4("N4 初級"),
    N3("N3 中級"),
    N2("N2 中高級"),
    N1("N1 高級");

    private final String displayName;

    Level(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() { return displayName; }

    /**
     * 從字串轉換（資料庫讀取、使用者輸入時使用）
     * 傳入 null 或空字串會回傳 null，代表「不限等級（全部混合）」
     */
    public static Level fromString(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
