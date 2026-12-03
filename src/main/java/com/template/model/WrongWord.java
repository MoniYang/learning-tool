package com.template.model;

/**
 * 錯題本的一筆：單字 + 累計答對/答錯次數
 *
 * 📝 對應資料表：user_vocab（JOIN vocab）
 */
public class WrongWord {
    private final Vocab vocab;
    private final int correctCount;
    private final int wrongCount;

    public WrongWord(Vocab vocab, int correctCount, int wrongCount) {
        this.vocab = vocab;
        this.correctCount = correctCount;
        this.wrongCount = wrongCount;
    }

    /** 一行顯示，例如：錯 3 次／對 1 次  [N3] 作法（さほう） 禮儀… */
    public String display() {
        return String.format("錯 %d 次／對 %d 次  %s", wrongCount, correctCount, vocab.display());
    }

    public Vocab getVocab() { return vocab; }
    public int getCorrectCount() { return correctCount; }
    public int getWrongCount() { return wrongCount; }
}
