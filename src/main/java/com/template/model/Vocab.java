package com.template.model;

import com.template.model.enums.Level;

/**
 * 單字模型
 *
 * 📝 對應資料表：vocab
 * 📝 一個 Vocab 物件 = vocab 表裡的一列
 */
public class Vocab {
    private int id;
    private String word;        // 日文單字，例如「作法」
    private String reading;     // 假名讀音，例如「さほう」
    private String meaning;     // 英文翻譯（原始資料來源）
    private String meaningZh;   // 繁體中文翻譯（可能沒有，例如 N4/N5 還沒翻譯）
    private Level level;        // N5 〜 N1

    // === 建構子 ===

    /** 新增用（還沒有 id） */
    public Vocab(String word, String reading, String meaning, String meaningZh, Level level) {
        this.word = word;
        this.reading = reading;
        this.meaning = meaning;
        this.meaningZh = meaningZh;
        this.level = level;
    }

    /** 從資料庫讀取用（有 id） */
    public Vocab(int id, String word, String reading, String meaning, String meaningZh, Level level) {
        this(word, reading, meaning, meaningZh, level);
        this.id = id;
    }

    // === 業務方法 ===

    /** 顯示用的中文意思：優先用 meaning_zh，沒有就用 meaning */
    public String getDisplayMeaning() {
        return (meaningZh != null && !meaningZh.isBlank()) ? meaningZh : meaning;
    }

    /** 一行顯示，例如：[N3] 作法（さほう） 禮儀、禮節、做法 */
    public String display() {
        String readingPart = (reading == null || reading.isBlank() || reading.equals(word))
                ? "" : "（" + reading + "）";
        return String.format("[%s] %s%s  %s", level, word, readingPart, getDisplayMeaning());
    }

    @Override
    public String toString() {
        return display();
    }

    // === Getter / Setter ===

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getWord() { return word; }
    public void setWord(String word) { this.word = word; }

    public String getReading() { return reading; }
    public void setReading(String reading) { this.reading = reading; }

    public String getMeaning() { return meaning; }
    public void setMeaning(String meaning) { this.meaning = meaning; }

    public String getMeaningZh() { return meaningZh; }
    public void setMeaningZh(String meaningZh) { this.meaningZh = meaningZh; }

    public Level getLevel() { return level; }
    public void setLevel(Level level) { this.level = level; }
}
