package com.template.service;

import com.template.dao.ChallengeDAO;
import com.template.dao.UserVocabDAO;
import com.template.dao.VocabDAO;
import com.template.model.Challenge;
import com.template.model.ChallengeQuestion;
import com.template.model.Vocab;
import com.template.model.WrongWord;
import com.template.model.enums.AnswerResult;
import com.template.model.enums.ChallengeMode;
import com.template.model.enums.Level;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 挑戰服務 — 出題、作答、暫停 / 繼續 / 放棄
 *
 * 📝 業務規則：
 *    - 題數 5〜50 題
 *    - 同一時間只能有一場未完成的挑戰（要先繼續或放棄，才能開新的）
 *    - 每題 4 個選項：1 個正確中文意思 + 3 個同等級的錯誤選項（不會出現同音字的意思）
 *    - 題型：基本 = 秀單字＋讀音；進階 = 只秀讀音（看不到漢字）
 *    - 跳過算答錯（會累計到錯題本）
 */
public class ChallengeService {

    public static final int MIN_QUESTIONS = 5;
    public static final int MAX_QUESTIONS = 50;
    public static final int CHOICES = 4;
    public static final int HISTORY_LIMIT = 10;

    private final ChallengeDAO challengeDAO = new ChallengeDAO();
    private final VocabDAO vocabDAO = new VocabDAO();
    private final UserVocabDAO userVocabDAO = new UserVocabDAO();

    /** 一題的選項：options 已打亂，correctIndex 是正確答案在 options 裡的位置（0 開始） */
    public record Choices(List<String> options, int correctIndex) {}

    // ==================== 開始挑戰 ====================

    /** 檢查題數是否合法；合法回傳 null，不合法回傳錯誤訊息 */
    public String validateCount(int count) {
        if (count < MIN_QUESTIONS || count > MAX_QUESTIONS) {
            return "題數必須在 " + MIN_QUESTIONS + "〜" + MAX_QUESTIONS + " 之間";
        }
        return null;
    }

    /**
     * 隨機出題開始新挑戰
     * @return 新挑戰；有未完成挑戰、題數不合法或建立失敗時回傳 null
     */
    public Challenge startRandom(int userId, Level level, ChallengeMode mode, int count) {
        if (validateCount(count) != null || getUnfinished(userId) != null) return null;
        List<Integer> ids = vocabDAO.findRandom(level, count).stream().map(Vocab::getId).toList();
        return create(userId, level, mode, ids);
    }

    /**
     * 用錯題本的字開始挑戰（錯最多次的優先，最多 count 題，順序打亂）
     * @return 新挑戰；沒有錯題、有未完成挑戰或建立失敗時回傳 null
     */
    public Challenge startFromWrongWords(int userId, ChallengeMode mode, int count) {
        if (getUnfinished(userId) != null) return null;
        List<Integer> ids = new ArrayList<>(userVocabDAO.findMostWrong(userId, count).stream()
                .map(WrongWord::getVocab).map(Vocab::getId).toList());
        if (ids.isEmpty()) return null;
        Collections.shuffle(ids);
        return create(userId, null, mode, ids);
    }

    private Challenge create(int userId, Level level, ChallengeMode mode, List<Integer> vocabIds) {
        if (vocabIds.isEmpty()) return null;
        int id = challengeDAO.create(userId, level, mode, vocabIds);
        return id > 0 ? challengeDAO.findById(id) : null;
    }

    // ==================== 查詢 ====================

    /** 目前未完成的挑戰；沒有回傳 null */
    public Challenge getUnfinished(int userId) {
        return challengeDAO.findUnfinished(userId);
    }

    public Challenge getById(int challengeId) {
        return challengeDAO.findById(challengeId);
    }

    public List<ChallengeQuestion> getQuestions(int challengeId) {
        return challengeDAO.findQuestions(challengeId);
    }

    public List<Challenge> getHistory(int userId) {
        return challengeDAO.findHistory(userId, HISTORY_LIMIT);
    }

    // ==================== 作答 ====================

    /** 產生這題的 4 個選項（正確答案 + 3 個錯誤選項，打亂順序） */
    public Choices buildChoices(Vocab vocab) {
        String answer = vocab.getDisplayMeaning();
        List<String> options = new ArrayList<>(vocabDAO.findDistractors(vocab, CHOICES - 1));
        options.add(answer);
        Collections.shuffle(options);
        return new Choices(options, options.indexOf(answer));
    }

    /** 送出一題的結果；回傳是否成功寫入 */
    public boolean submitAnswer(int userId, ChallengeQuestion q, AnswerResult result, int elapsedSeconds) {
        boolean ok = challengeDAO.recordAnswer(userId, q.getChallengeId(), q.getQuestionNo(),
                q.getVocab().getId(), result, elapsedSeconds);
        if (ok) q.setResult(result);
        return ok;
    }

    // ==================== 狀態 ====================

    public boolean pause(int challengeId, int elapsedSeconds) {
        return challengeDAO.pause(challengeId, elapsedSeconds);
    }

    public boolean resume(int challengeId) {
        return challengeDAO.resume(challengeId);
    }

    public boolean finish(int challengeId, int elapsedSeconds) {
        return challengeDAO.finish(challengeId, elapsedSeconds);
    }

    public boolean abandon(int challengeId, int elapsedSeconds) {
        return challengeDAO.abandon(challengeId, elapsedSeconds);
    }
}
