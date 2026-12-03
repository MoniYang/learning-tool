package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.Vocab;
import com.template.model.enums.Level;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 單字 DAO — 負責 vocab 表的所有 SQL
 *
 * 📝 單字資料是事先匯入的（sql/seed_vocab.sql），使用者只會「讀」，
 *    所以這裡目前只有查詢方法。之後要做管理者新增/修改單字再加。
 *
 * 📝 level 參數傳 null = 不限等級（N3〜N1 混合）
 */
public class VocabDAO {

    /** 每個查詢都用同一組欄位（明確列出欄位，不用 SELECT *） */
    private static final String COLUMNS = "id, word, reading, meaning, meaning_zh, level";

    // ==================== READ ====================

    /** 依 ID 查單字，找不到回傳 null */
    public Vocab findById(int id) {
        String sql = "SELECT " + COLUMNS + " FROM vocab WHERE id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return mapRow(rs);
            }
        } catch (SQLException e) {
            System.err.println("❌ 查詢單字失敗: " + e.getMessage());
        }
        return null;
    }

    /**
     * 依等級分頁列出單字（照 id 順序）
     * 例：findByLevel(Level.N3, 20, 0)  → N3 第 1〜20 個
     *     findByLevel(Level.N3, 20, 20) → N3 第 21〜40 個
     */
    public List<Vocab> findByLevel(Level level, int limit, int offset) {
        String sql = "SELECT " + COLUMNS + " FROM vocab"
                + " WHERE (?::text IS NULL OR level = ?)"
                + " ORDER BY id LIMIT ? OFFSET ?";

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String lv = (level == null) ? null : level.name();
            ps.setString(1, lv);
            ps.setString(2, lv);
            ps.setInt(3, limit);
            ps.setInt(4, offset);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            System.err.println("❌ 依等級查詢失敗: " + e.getMessage());
        }
        return list;
    }

    /** 隨機抽 n 個單字（挑戰模式出題用） */
    public List<Vocab> findRandom(Level level, int n) {
        String sql = "SELECT " + COLUMNS + " FROM vocab"
                + " WHERE (?::text IS NULL OR level = ?)"
                + " ORDER BY random() LIMIT ?";

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String lv = (level == null) ? null : level.name();
            ps.setString(1, lv);
            ps.setString(2, lv);
            ps.setInt(3, n);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            System.err.println("❌ 隨機抽題失敗: " + e.getMessage());
        }
        return list;
    }

    /** 搜尋單字：日文、讀音、中文意思任一包含關鍵字就算（最多回傳 limit 筆） */
    public List<Vocab> search(String keyword, int limit) {
        String sql = "SELECT " + COLUMNS + " FROM vocab"
                + " WHERE word ILIKE ? OR reading ILIKE ? OR meaning_zh ILIKE ?"
                + " ORDER BY id LIMIT ?";

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String pattern = "%" + keyword + "%";
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setInt(4, limit);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            System.err.println("❌ 搜尋單字失敗: " + e.getMessage());
        }
        return list;
    }

    /** 某等級共有幾個單字（level = null 表示全部），分頁算總頁數用 */
    public int countByLevel(Level level) {
        String sql = "SELECT COUNT(*) FROM vocab WHERE (?::text IS NULL OR level = ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String lv = (level == null) ? null : level.name();
            ps.setString(1, lv);
            ps.setString(2, lv);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            System.err.println("❌ 統計單字失敗: " + e.getMessage());
        }
        return 0;
    }

    /** 各等級的單字數，例如 {N3=2140, N2=1811, N1=2699} */
    public Map<Level, Integer> countAllLevels() {
        Map<Level, Integer> result = new LinkedHashMap<>();
        for (Level lv : Level.values()) result.put(lv, 0);

        String sql = "SELECT level, COUNT(*) AS cnt FROM vocab GROUP BY level";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Level lv = Level.fromString(rs.getString("level"));
                if (lv != null) result.put(lv, rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            System.err.println("❌ 統計單字失敗: " + e.getMessage());
        }
        return result;
    }

    // ==================== 背單字 / 出題用 ====================

    /**
     * 某人「還沒背」的單字，照 id 順序取前 limit 個（背單字模式用）
     * 沒有 user_vocab 紀錄、或 memorized = false 都算還沒背
     */
    public List<Vocab> findNotMemorized(int userId, Level level, int limit) {
        String sql = "SELECT " + COLUMNS + " FROM vocab v"
                + " WHERE (?::text IS NULL OR v.level = ?)"
                + "   AND NOT EXISTS (SELECT 1 FROM user_vocab uv"
                + "                   WHERE uv.user_id = ? AND uv.vocab_id = v.id AND uv.memorized)"
                + " ORDER BY v.id LIMIT ?";

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String lv = (level == null) ? null : level.name();
            ps.setString(1, lv);
            ps.setString(2, lv);
            ps.setInt(3, userId);
            ps.setInt(4, limit);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            System.err.println("❌ 查詢未背單字失敗: " + e.getMessage());
        }
        return list;
    }

    /**
     * 隨機抽 n 個「錯誤選項」的中文意思（挑戰選擇題用），從同等級的字抽
     * 會排除：
     *   - 正確答案本身，以及意思跟正確答案一樣的字
     *   - 跟正確答案「同音」的字的意思（例如題目是 まく，就不會出現 幕、巻く 的意思，
     *     不然進階模式只看讀音時，會有兩個選項都對）
     */
    public List<String> findDistractors(Vocab answer, int n) {
        String sql = """
            SELECT meaning_zh FROM (
                SELECT DISTINCT meaning_zh FROM vocab
                WHERE level = ? AND id <> ? AND meaning_zh IS NOT NULL AND meaning_zh <> ?
                  AND reading <> ?
                  AND meaning_zh NOT IN (SELECT meaning_zh FROM vocab
                                         WHERE reading = ? AND meaning_zh IS NOT NULL)
            ) t
            ORDER BY random() LIMIT ?
            """;

        List<String> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, answer.getLevel().name());
            ps.setInt(2, answer.getId());
            ps.setString(3, answer.getDisplayMeaning());
            ps.setString(4, answer.getReading());
            ps.setString(5, answer.getReading());
            ps.setInt(6, n);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(rs.getString(1));
        } catch (SQLException e) {
            System.err.println("❌ 產生選項失敗: " + e.getMessage());
        }
        return list;
    }

    // ==================== 共用方法 ====================

    /** 🔧 將 ResultSet 的一列轉成 Vocab 物件 */
    private Vocab mapRow(ResultSet rs) throws SQLException {
        return new Vocab(
            rs.getInt("id"),
            rs.getString("word"),
            rs.getString("reading"),
            rs.getString("meaning"),
            rs.getString("meaning_zh"),
            Level.fromString(rs.getString("level"))
        );
    }
}
