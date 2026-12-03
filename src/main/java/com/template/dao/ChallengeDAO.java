package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.Challenge;
import com.template.model.ChallengeQuestion;
import com.template.model.Vocab;
import com.template.model.enums.AnswerResult;
import com.template.model.enums.ChallengeMode;
import com.template.model.enums.ChallengeStatus;
import com.template.model.enums.Level;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 挑戰 DAO — 負責 challenges、challenge_answers 兩張表
 *
 * 📝 「建立挑戰」和「作答」都會同時寫好幾張表，所以用 交易（transaction）：
 *    conn.setAutoCommit(false) → 全部成功才 commit()，中途出錯就 rollback()，
 *    不會出現「挑戰建好了但題目沒存」這種寫一半的資料。
 */
public class ChallengeDAO {

    /** 查挑戰時共用的 SELECT（answered = 已作答題數，從 challenge_answers 算出來） */
    private static final String SELECT_CHALLENGE = """
        SELECT c.id, c.user_id, c.level, c.mode, c.total, c.correct, c.status, c.elapsed_seconds,
               c.started_at, c.finished_at,
               (SELECT COUNT(*) FROM challenge_answers ca
                WHERE ca.challenge_id = c.id AND ca.result IS NOT NULL) AS answered
        FROM challenges c
        """;

    // ==================== CREATE ====================

    /**
     * 建立一場挑戰，並依順序存好每一題要考的單字
     * @param level    null = N3〜N1 混合
     * @param mode     基本 / 進階
     * @param vocabIds 題目單字 id（順序 = 題號順序）
     * @return 新挑戰 id；失敗回傳 -1
     */
    public int create(int userId, Level level, ChallengeMode mode, List<Integer> vocabIds) {
        String insertChallenge = "INSERT INTO challenges (user_id, level, mode, total) VALUES (?, ?, ?, ?) RETURNING id";
        String insertQuestion  = "INSERT INTO challenge_answers (challenge_id, question_no, vocab_id) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps1 = conn.prepareStatement(insertChallenge);
                 PreparedStatement ps2 = conn.prepareStatement(insertQuestion)) {

                // 1. 新增挑戰，拿到 id
                ps1.setInt(1, userId);
                ps1.setString(2, level == null ? null : level.name());
                ps1.setString(3, mode.getDbValue());
                ps1.setInt(4, vocabIds.size());
                ResultSet rs = ps1.executeQuery();   // 有 RETURNING，所以用 executeQuery 拿回 id
                rs.next();
                int challengeId = rs.getInt("id");

                // 2. 一次新增所有題目（addBatch = 先收集起來，executeBatch 一起送出）
                for (int i = 0; i < vocabIds.size(); i++) {
                    ps2.setInt(1, challengeId);
                    ps2.setInt(2, i + 1);            // 題號從 1 開始
                    ps2.setInt(3, vocabIds.get(i));
                    ps2.addBatch();
                }
                ps2.executeBatch();

                conn.commit();
                return challengeId;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("❌ 建立挑戰失敗: " + e.getMessage());
        }
        return -1;
    }

    // ==================== READ ====================

    /** 依 id 查挑戰 */
    public Challenge findById(int challengeId) {
        String sql = SELECT_CHALLENGE + " WHERE c.id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, challengeId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapChallenge(rs);
        } catch (SQLException e) {
            System.err.println("❌ 查詢挑戰失敗: " + e.getMessage());
        }
        return null;
    }

    /** 某人最近一場「還沒結束」（作答中 / 暫停）的挑戰；沒有回傳 null */
    public Challenge findUnfinished(int userId) {
        String sql = SELECT_CHALLENGE
                + " WHERE c.user_id = ? AND c.status IN ('in_progress', 'paused')"
                + " ORDER BY c.started_at DESC LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapChallenge(rs);
        } catch (SQLException e) {
            System.err.println("❌ 查詢未完成挑戰失敗: " + e.getMessage());
        }
        return null;
    }

    /** 某人最近的挑戰紀錄（新的在前） */
    public List<Challenge> findHistory(int userId, int limit) {
        String sql = SELECT_CHALLENGE + " WHERE c.user_id = ? ORDER BY c.started_at DESC LIMIT ?";
        List<Challenge> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapChallenge(rs));
        } catch (SQLException e) {
            System.err.println("❌ 查詢挑戰紀錄失敗: " + e.getMessage());
        }
        return list;
    }

    /** 一場挑戰的所有題目（照題號排序，含題目單字與作答結果） */
    public List<ChallengeQuestion> findQuestions(int challengeId) {
        String sql = """
            SELECT ca.question_no, ca.result,
                   v.id, v.word, v.reading, v.meaning, v.meaning_zh, v.level
            FROM challenge_answers ca
            JOIN vocab v ON v.id = ca.vocab_id
            WHERE ca.challenge_id = ?
            ORDER BY ca.question_no
            """;
        List<ChallengeQuestion> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, challengeId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Vocab v = new Vocab(rs.getInt("id"), rs.getString("word"), rs.getString("reading"),
                        rs.getString("meaning"), rs.getString("meaning_zh"),
                        Level.fromString(rs.getString("level")));
                list.add(new ChallengeQuestion(challengeId, rs.getInt("question_no"), v,
                        AnswerResult.fromDb(rs.getString("result"))));
            }
        } catch (SQLException e) {
            System.err.println("❌ 查詢題目失敗: " + e.getMessage());
        }
        return list;
    }

    /** 某人已完成挑戰的統計：{場數, 總題數, 總答對數} */
    public int[] getFinishedStats(int userId) {
        String sql = "SELECT COUNT(*), COALESCE(SUM(total), 0), COALESCE(SUM(correct), 0)"
                + " FROM challenges WHERE user_id = ? AND status = 'finished'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3)};
        } catch (SQLException e) {
            System.err.println("❌ 統計挑戰失敗: " + e.getMessage());
        }
        return new int[]{0, 0, 0};
    }

    // ==================== UPDATE ====================

    /**
     * 記錄一題的作答結果（交易：三張表一起更新）
     *   1. challenge_answers：寫入結果與作答時間（只有還沒作答的題目才會寫入，避免重複計分）
     *   2. challenges：答對就 correct + 1，並存下目前已用秒數
     *   3. user_vocab：累計這個字的答對 / 答錯次數（跳過算答錯，會進錯題本）
     */
    public boolean recordAnswer(int userId, int challengeId, int questionNo, int vocabId,
                                AnswerResult result, int elapsedSeconds) {
        String updateAnswer = """
            UPDATE challenge_answers SET result = ?, answered_at = now()
            WHERE challenge_id = ? AND question_no = ? AND result IS NULL
            """;
        String updateChallenge = """
            UPDATE challenges SET correct = correct + ?, elapsed_seconds = ?
            WHERE id = ?
            """;
        String upsertUserVocab = """
            INSERT INTO user_vocab (user_id, vocab_id, correct_count, wrong_count)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (user_id, vocab_id) DO UPDATE
            SET correct_count = user_vocab.correct_count + EXCLUDED.correct_count,
                wrong_count   = user_vocab.wrong_count   + EXCLUDED.wrong_count,
                updated_at    = now()
            """;

        int correctAdd = (result == AnswerResult.CORRECT) ? 1 : 0;
        int wrongAdd   = (result == AnswerResult.CORRECT) ? 0 : 1;

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps1 = conn.prepareStatement(updateAnswer);
                 PreparedStatement ps2 = conn.prepareStatement(updateChallenge);
                 PreparedStatement ps3 = conn.prepareStatement(upsertUserVocab)) {

                ps1.setString(1, result.getDbValue());
                ps1.setInt(2, challengeId);
                ps1.setInt(3, questionNo);
                if (ps1.executeUpdate() == 0) {   // 這題已經答過了 → 什麼都不改
                    conn.rollback();
                    return false;
                }

                ps2.setInt(1, correctAdd);
                ps2.setInt(2, elapsedSeconds);
                ps2.setInt(3, challengeId);
                ps2.executeUpdate();

                ps3.setInt(1, userId);
                ps3.setInt(2, vocabId);
                ps3.setInt(3, correctAdd);
                ps3.setInt(4, wrongAdd);
                ps3.executeUpdate();

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("❌ 記錄作答失敗: " + e.getMessage());
        }
        return false;
    }

    /** 暫停：狀態改 paused，記下暫停時間與已用秒數 */
    public boolean pause(int challengeId, int elapsedSeconds) {
        String sql = "UPDATE challenges SET status = 'paused', paused_at = now(), elapsed_seconds = ?"
                + " WHERE id = ? AND status IN ('in_progress', 'paused')";
        return updateStatus(sql, elapsedSeconds, challengeId, "暫停");
    }

    /** 繼續作答：狀態改回 in_progress */
    public boolean resume(int challengeId) {
        String sql = "UPDATE challenges SET status = 'in_progress' WHERE id = ? AND status IN ('in_progress', 'paused')";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, challengeId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("❌ 繼續挑戰失敗: " + e.getMessage());
        }
        return false;
    }

    /** 完成：狀態改 finished，記下結束時間與總秒數 */
    public boolean finish(int challengeId, int elapsedSeconds) {
        String sql = "UPDATE challenges SET status = 'finished', finished_at = now(), elapsed_seconds = ?"
                + " WHERE id = ? AND status IN ('in_progress', 'paused')";
        return updateStatus(sql, elapsedSeconds, challengeId, "完成");
    }

    /** 放棄：狀態改 abandoned，記下結束時間與已用秒數 */
    public boolean abandon(int challengeId, int elapsedSeconds) {
        String sql = "UPDATE challenges SET status = 'abandoned', finished_at = now(), elapsed_seconds = ?"
                + " WHERE id = ? AND status IN ('in_progress', 'paused')";
        return updateStatus(sql, elapsedSeconds, challengeId, "放棄");
    }

    // ==================== 共用方法 ====================

    /** 🔧 執行「SET ... elapsed_seconds = ? WHERE id = ?」這種狀態更新 */
    private boolean updateStatus(String sql, int elapsedSeconds, int challengeId, String action) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, elapsedSeconds);
            ps.setInt(2, challengeId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("❌ " + action + "挑戰失敗: " + e.getMessage());
        }
        return false;
    }

    /** 🔧 ResultSet 的一列 → Challenge 物件 */
    private Challenge mapChallenge(ResultSet rs) throws SQLException {
        Timestamp finished = rs.getTimestamp("finished_at");
        return new Challenge(
            rs.getInt("id"),
            rs.getInt("user_id"),
            Level.fromString(rs.getString("level")),
            ChallengeMode.fromDb(rs.getString("mode")),
            rs.getInt("total"),
            rs.getInt("correct"),
            rs.getInt("answered"),
            ChallengeStatus.fromDb(rs.getString("status")),
            rs.getInt("elapsed_seconds"),
            rs.getTimestamp("started_at").toLocalDateTime(),
            finished == null ? null : finished.toLocalDateTime()
        );
    }
}
