package com.template.service;

import com.template.dao.ChallengeDAO;
import com.template.dao.UserVocabDAO;
import com.template.dao.VocabDAO;
import com.template.model.Vocab;
import com.template.model.WrongWord;
import com.template.model.enums.Level;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 學習服務 — 一般模式（背單字）、錯題本、學習統計
 */
public class StudyService {

    /** 背單字時一輪顯示幾個字 */
    public static final int STUDY_BATCH = 10;

    /** 錯題本最多列幾筆 */
    public static final int WRONG_LIMIT = 30;

    /** 「近期錯題」看最近幾天 */
    public static final int RECENT_DAYS = 7;

    private final VocabDAO vocabDAO = new VocabDAO();
    private final UserVocabDAO userVocabDAO = new UserVocabDAO();
    private final ChallengeDAO challengeDAO = new ChallengeDAO();

    // ==================== 背單字 ====================

    /**
     * 下一批還沒背的字（level = null 表示不限等級）
     * @param exclude 這輪按過「還沒」的字，不要再出現
     */
    public List<Vocab> getNextBatch(int userId, Level level, Set<Integer> exclude) {
        // 多抓 exclude.size() 個，扣掉要排除的字之後才夠一批
        return vocabDAO.findNotMemorized(userId, level, STUDY_BATCH + exclude.size()).stream()
                .filter(v -> !exclude.contains(v.getId()))
                .limit(STUDY_BATCH)
                .toList();
    }

    public boolean markMemorized(int userId, int vocabId) {
        return userVocabDAO.markMemorized(userId, vocabId);
    }

    public boolean unmarkMemorized(int userId, int vocabId) {
        return userVocabDAO.unmarkMemorized(userId, vocabId);
    }

    // ==================== 錯題本 ====================

    public List<WrongWord> getMostWrong(int userId) {
        return userVocabDAO.findMostWrong(userId, WRONG_LIMIT);
    }

    public List<Vocab> getRecentWrong(int userId) {
        return userVocabDAO.findRecentWrong(userId, RECENT_DAYS, WRONG_LIMIT);
    }

    // ==================== 統計 ====================

    /** 各等級總字數 */
    public Map<Level, Integer> getLevelCounts() {
        return vocabDAO.countAllLevels();
    }

    /** 各等級已背字數 */
    public Map<Level, Integer> getMemorizedCounts(int userId) {
        return userVocabDAO.countMemorizedByLevel(userId);
    }

    /** 已完成挑戰：{場數, 總題數, 總答對數} */
    public int[] getChallengeStats(int userId) {
        return challengeDAO.getFinishedStats(userId);
    }

    /** 百分比（分母 0 時回傳 0） */
    public static int percent(int part, int whole) {
        return whole == 0 ? 0 : Math.round(part * 100f / whole);
    }
}
