package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.Vocab;
import com.template.model.WrongWord;
import com.template.model.enums.Level;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 背誦狀態 DAO — 負責 user_vocab 表的所有 SQL
 *
 * 📝 一個會員對一個單字只有一筆（PRIMARY KEY (user_id, vocab_id)），
 *    所以寫入都用 INSERT ... ON CONFLICT DO UPDATE（沒有就新增、有就更新）
 */
public class UserVocabDAO {

    // ==================== 背單字（一般模式） ====================

    /** 標記某個人背了某個單字；已經有紀錄就更新。成功回傳 true */
    public boolean markMemorized(int userId, int vocabId) {
        String sql = """
            INSERT INTO user_vocab (user_id, vocab_id, memorized)
            VALUES (?, ?, true)
            ON CONFLICT (user_id, vocab_id) DO UPDATE
            SET memorized  = true,
                updated_at = now()
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, vocabId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("❌ 標記已背失敗: " + e.getMessage());
        }
        return false;
    }

    /** 取消「已背」標記（保留答對/答錯次數） */
    public boolean unmarkMemorized(int userId, int vocabId) {
        String sql = "UPDATE user_vocab SET memorized = false, updated_at = now()"
                + " WHERE user_id = ? AND vocab_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, vocabId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("❌ 取消已背失敗: " + e.getMessage());
        }
        return false;
    }

    /** 某人各等級背了幾個字，例如 {N3=120, N2=0, N1=3} */
    public Map<Level, Integer> countMemorizedByLevel(int userId) {
        Map<Level, Integer> result = new LinkedHashMap<>();
        for (Level lv : Level.values()) result.put(lv, 0);

        String sql = """
            SELECT v.level, COUNT(*) AS cnt
            FROM user_vocab uv
            JOIN vocab v ON v.id = uv.vocab_id
            WHERE uv.user_id = ? AND uv.memorized
            GROUP BY v.level
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Level lv = Level.fromString(rs.getString("level"));
                if (lv != null) result.put(lv, rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            System.err.println("❌ 統計已背單字失敗: " + e.getMessage());
        }
        return result;
    }

    // ==================== 錯題本 ====================

    /** 累計答錯次數最多的字（wrong_count > 0），錯越多排越前面 */
    public List<WrongWord> findMostWrong(int userId, int limit) {
        String sql = """
            SELECT v.id, v.word, v.reading, v.meaning, v.meaning_zh, v.level,
                   uv.correct_count, uv.wrong_count
            FROM user_vocab uv
            JOIN vocab v ON v.id = uv.vocab_id
            WHERE uv.user_id = ? AND uv.wrong_count > 0
            ORDER BY uv.wrong_count DESC, uv.updated_at DESC
            LIMIT ?
            """;

        List<WrongWord> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Vocab v = new Vocab(rs.getInt("id"), rs.getString("word"), rs.getString("reading"),
                        rs.getString("meaning"), rs.getString("meaning_zh"),
                        Level.fromString(rs.getString("level")));
                list.add(new WrongWord(v, rs.getInt("correct_count"), rs.getInt("wrong_count")));
            }
        } catch (SQLException e) {
            System.err.println("❌ 查詢錯題失敗: " + e.getMessage());
        }
        return list;
    }

    /** 最近 days 天內在挑戰中答錯或跳過的字（不重複，最近答錯的排前面） */
    public List<Vocab> findRecentWrong(int userId, int days, int limit) {
        String sql = """
            SELECT v.id, v.word, v.reading, v.meaning, v.meaning_zh, v.level
            FROM challenge_answers ca
            JOIN challenges c ON c.id = ca.challenge_id
            JOIN vocab v      ON v.id = ca.vocab_id
            WHERE c.user_id = ?
              AND ca.result IN ('wrong', 'skipped')
              AND ca.answered_at >= now() - make_interval(days => ?)
            GROUP BY v.id
            ORDER BY MAX(ca.answered_at) DESC
            LIMIT ?
            """;

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, days);
            ps.setInt(3, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new Vocab(rs.getInt("id"), rs.getString("word"), rs.getString("reading"),
                        rs.getString("meaning"), rs.getString("meaning_zh"),
                        Level.fromString(rs.getString("level"))));
            }
        } catch (SQLException e) {
            System.err.println("❌ 查詢近期錯題失敗: " + e.getMessage());
        }
        return list;
    }
}
