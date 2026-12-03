package com.template.service;

import com.template.dao.VocabDAO;
import com.template.model.Vocab;
import com.template.model.enums.Level;
import com.template.util.CsvParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 單字 CSV 同步 — 讓資料庫的 vocab 表跟 data/vocab/n1.csv 〜 n5.csv 一致
 *
 * 📝 CSV 格式（第一列是欄位名稱）：
 *      word,reading,meaning,meaning_zh
 *      作法,さほう,"manners, etiquette",禮儀、禮節、做法
 *    - word、meaning 必填；reading 空白 = 跟 word 一樣（純假名的字）；meaning_zh 可以空白
 *    - 等級由檔名決定：n3.csv 裡的字就是 N3
 *
 * 📝 同步規則（用「單字＋讀音」判斷是不是同一個字）：
 *    - CSV 有、資料庫沒有 → 新增
 *    - 兩邊都有但內容不同 → 更新（單字 id 不變，背誦紀錄、錯題都會保留）
 *    - 資料庫有、CSV 沒有 → 刪除（⚠️ 這個字的背誦紀錄、挑戰紀錄會一起刪掉）
 *
 * 📝 安全機制：某個等級的 CSV 不存在、讀不到任何一列、或有格式錯誤時，
 *    那個等級整個跳過不動，避免不小心把資料庫的字刪光。
 */
public class VocabImportService {

    /** 預設的 CSV 資料夾（相對於執行程式時的資料夾，也就是專案根目錄） */
    public static final Path DEFAULT_DIR = Path.of("data", "vocab");

    private final VocabDAO vocabDAO = new VocabDAO();

    /** 一個等級的同步結果 */
    public record LevelResult(Level level, int inserted, int updated, int deleted, int total, String error) {
        public boolean skipped() { return error != null; }
        public boolean changed() { return inserted + updated + deleted > 0; }
    }

    /** 同步所有等級；資料夾不存在時回傳空 List */
    public List<LevelResult> syncAll(Path dir) {
        List<LevelResult> results = new ArrayList<>();
        if (!Files.isDirectory(dir)) return results;
        for (Level level : Level.values()) {
            results.add(syncLevel(dir, level));
        }
        return results;
    }

    /** 同步一個等級 */
    public LevelResult syncLevel(Path dir, Level level) {
        Path file = dir.resolve(level.name().toLowerCase() + ".csv");
        if (!Files.exists(file)) {
            return new LevelResult(level, 0, 0, 0, 0, "找不到 " + file);
        }

        List<Map<String, String>> rows;
        try {
            rows = CsvParser.read(file);
        } catch (IOException e) {
            return new LevelResult(level, 0, 0, 0, 0, "讀取失敗：" + e.getMessage());
        }

        // 檢查每一列，並用「單字＋讀音」去除重複
        Map<String, Vocab> words = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int lineNo = i + 2;   // +1 是 header，+1 是因為從第 1 列開始算
            String word = clean(row.get("word"));
            String reading = clean(row.get("reading"));
            String meaning = clean(row.get("meaning"));
            String meaningZh = clean(row.get("meaning_zh"));

            if (word.isEmpty())    { errors.add("第 " + lineNo + " 列 word 是空的"); continue; }
            if (meaning.isEmpty()) { errors.add("第 " + lineNo + " 列 meaning 是空的（" + word + "）"); continue; }
            if (reading.isEmpty()) reading = word;   // 純假名的字

            words.put(word + "\t" + reading,
                    new Vocab(word, reading, meaning, meaningZh.isEmpty() ? null : meaningZh, level));
        }

        if (!errors.isEmpty()) {
            String first = String.join("；", errors.subList(0, Math.min(3, errors.size())));
            return new LevelResult(level, 0, 0, 0, 0,
                    "CSV 有 " + errors.size() + " 個錯誤，這個等級先不同步：" + first);
        }
        if (words.isEmpty()) {
            return new LevelResult(level, 0, 0, 0, 0, "CSV 沒有任何單字，這個等級先不同步");
        }

        int[] counts = vocabDAO.syncLevel(level, new ArrayList<>(words.values()));
        if (counts == null) {
            return new LevelResult(level, 0, 0, 0, 0, "寫入資料庫失敗");
        }
        return new LevelResult(level, counts[0], counts[1], counts[2], words.size(), null);
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
