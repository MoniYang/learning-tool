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
 * 📝 單字資料來自 data/vocab/n1.csv 〜 n5.csv，程式啟動時由 syncLevel() 同步進資料庫；
 *    其他方法都是查詢。
 *
 * 📝 level 參數傳 null = 不限等級（全部混合）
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

    /** 搜尋單字：日文、讀音、中文或英文意思任一包含關鍵字就算（最多回傳 limit 筆） */
    public List<Vocab> search(String keyword, int limit) {
        String sql = "SELECT " + COLUMNS + " FROM vocab"
                + " WHERE word ILIKE ? OR reading ILIKE ? OR meaning_zh ILIKE ? OR meaning ILIKE ?"
                + " ORDER BY id LIMIT ?";

        List<Vocab> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String pattern = "%" + keyword + "%";
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setInt(5, limit);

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
        // 「顯示用的意思」= 有中文用中文，沒有就用英文（N4/N5 目前只有英文）
        String sql = """
            SELECT m FROM (
                SELECT DISTINCT COALESCE(NULLIF(meaning_zh, ''), meaning) AS m FROM vocab
                WHERE level = ? AND id <> ? AND reading <> ?
            ) t
            WHERE m <> ?
              AND m NOT IN (SELECT COALESCE(NULLIF(meaning_zh, ''), meaning) FROM vocab WHERE reading = ?)
            ORDER BY random() LIMIT ?
            """;

        List<String> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, answer.getLevel().name());
            ps.setInt(2, answer.getId());
            ps.setString(3, answer.getReading());
            ps.setString(4, answer.getDisplayMeaning());
            ps.setString(5, answer.getReading());
            ps.setInt(6, n);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(rs.getString(1));
        } catch (SQLException e) {
            System.err.println("❌ 產生選項失敗: " + e.getMessage());
        }
        return list;
    }

    // ==================== CSV 同步 ====================

    /**
     * 讓資料庫裡某個等級的單字，變成跟 words 完全一樣（交易：全部成功才生效）
     *   1. 把 CSV 的字先放進暫存表 vocab_import
     *   2. 刪除：資料庫有、CSV 沒有的字
     *   3. 新增 / 更新：用 (word, reading, level) 判斷是不是同一個字；內容沒變的不動
     * @return {新增數, 更新數, 刪除數}；失敗回傳 null
     */
    public int[] syncLevel(Level level, List<Vocab> words) {
        String createTemp = """
            CREATE TEMP TABLE vocab_import (word TEXT, reading TEXT, meaning TEXT, meaning_zh TEXT)
            ON COMMIT DROP
            """;
        String insertTemp = "INSERT INTO vocab_import (word, reading, meaning, meaning_zh) VALUES (?, ?, ?, ?)";
        String delete = """
            DELETE FROM vocab v
            WHERE v.level = ?
              AND NOT EXISTS (SELECT 1 FROM vocab_import i WHERE i.word = v.word AND i.reading = v.reading)
            """;
        String upsert = """
            INSERT INTO vocab (word, reading, meaning, meaning_zh, level)
            SELECT word, reading, meaning, meaning_zh, ? FROM vocab_import
            ON CONFLICT (word, reading, level) DO UPDATE
            SET meaning = EXCLUDED.meaning, meaning_zh = EXCLUDED.meaning_zh
            WHERE (vocab.meaning, vocab.meaning_zh) IS DISTINCT FROM (EXCLUDED.meaning, EXCLUDED.meaning_zh)
            """;

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try (Statement st = conn.createStatement();
                 PreparedStatement psTemp = conn.prepareStatement(insertTemp);
                 PreparedStatement psDelete = conn.prepareStatement(delete);
                 PreparedStatement psUpsert = conn.prepareStatement(upsert)) {

                int before = countLevel(conn, level);

                st.execute(createTemp);
                for (Vocab v : words) {
                    psTemp.setString(1, v.getWord());
                    psTemp.setString(2, v.getReading());
                    psTemp.setString(3, v.getMeaning());
                    psTemp.setString(4, v.getMeaningZh());
                    psTemp.addBatch();
                }
                psTemp.executeBatch();

                psDelete.setString(1, level.name());
                int deleted = psDelete.executeUpdate();

                psUpsert.setString(1, level.name());
                int affected = psUpsert.executeUpdate();   // 新增 + 有變動的更新

                int after = countLevel(conn, level);
                conn.commit();

                int inserted = after - before + deleted;
                return new int[]{inserted, affected - inserted, deleted};
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("❌ 同步 " + level + " 單字失敗: " + e.getMessage());
        }
        return null;
    }

    /** 🔧 用同一條連線（同一個交易）算某等級有幾個字 */
    private int countLevel(Connection conn, Level level) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM vocab WHERE level = ?")) {
            ps.setString(1, level.name());
            ResultSet rs = ps.executeQuery();
            rs.next();
            return rs.getInt(1);
        }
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
