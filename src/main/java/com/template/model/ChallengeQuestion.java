package com.template.model;

import com.template.model.enums.AnswerResult;

/**
 * 挑戰裡的一題
 *
 * 📝 對應資料表：challenge_answers（JOIN vocab 帶出題目單字）
 */
public class ChallengeQuestion {
    private final int challengeId;
    private final int questionNo;     // 第幾題（從 1 開始）
    private final Vocab vocab;        // 考哪個單字
    private AnswerResult result;      // null = 還沒作答

    public ChallengeQuestion(int challengeId, int questionNo, Vocab vocab, AnswerResult result) {
        this.challengeId = challengeId;
        this.questionNo = questionNo;
        this.vocab = vocab;
        this.result = result;
    }

    public boolean isAnswered() { return result != null; }

    public int getChallengeId() { return challengeId; }
    public int getQuestionNo() { return questionNo; }
    public Vocab getVocab() { return vocab; }
    public AnswerResult getResult() { return result; }
    public void setResult(AnswerResult result) { this.result = result; }
}
