package com.template.service;

import com.template.dao.VocabDAO;
import com.template.model.Vocab;
import com.template.model.enums.Level;
import java.util.List;
import java.util.Map;

/**
 * 單字服務 — 瀏覽 / 搜尋單字的業務邏輯
 *
 * 📝 這裡負責「規則」：一頁幾個字、頁碼超出範圍怎麼辦、關鍵字要多長…
 *    SQL 交給 VocabDAO，顯示交給 View。
 */
public class VocabService {

    /** 瀏覽時一頁顯示幾個單字 */
    public static final int PAGE_SIZE = 20;

    /** 搜尋最多回傳幾筆 */
    public static final int SEARCH_LIMIT = 30;

    private final VocabDAO vocabDAO = new VocabDAO();

    // ==================== 瀏覽 ====================

    /** 各等級的單字數，例如 {N3=2140, N2=1811, N1=2699} */
    public Map<Level, Integer> getLevelCounts() {
        return vocabDAO.countAllLevels();
    }

    /** 某等級共有幾頁（level = null 表示全部等級），至少 1 頁 */
    public int getTotalPages(Level level) {
        int count = vocabDAO.countByLevel(level);
        return Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /**
     * 取得某等級的第 page 頁（從 1 開始）
     * 頁碼超出範圍會自動拉回第 1 頁或最後一頁
     */
    public List<Vocab> getPage(Level level, int page) {
        int safePage = clampPage(level, page);
        int offset = (safePage - 1) * PAGE_SIZE;
        return vocabDAO.findByLevel(level, PAGE_SIZE, offset);
    }

    /** 把頁碼限制在 1 ~ 總頁數之間 */
    public int clampPage(Level level, int page) {
        int total = getTotalPages(level);
        if (page < 1) return 1;
        return Math.min(page, total);
    }

    // ==================== 搜尋 ====================

    /**
     * 搜尋單字（日文、讀音、中文意思）
     * @return 符合的單字；關鍵字空白時回傳空 List
     */
    public List<Vocab> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return vocabDAO.search(keyword.trim(), SEARCH_LIMIT);
    }
}
