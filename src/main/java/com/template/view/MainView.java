package com.template.view;

import com.template.dao.UserDAO;
import com.template.model.User;
import com.template.model.Vocab;
import com.template.model.enums.Level;
import com.template.service.StudyService;
import com.template.service.VocabService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * 主畫面 — 登入 / 註冊、主選單、瀏覽與搜尋單字、學習統計
 *
 * 📝 View 的職責：
 *    - 顯示選單（System.out.println）
 *    - 接收輸入（Scanner）
 *    - 呼叫 Service 處理業務邏輯
 *    - 顯示結果
 *
 * 📝 View 不直接碰 SQL！
 *    背單字 / 錯題本在 StudyView，挑戰模式在 ChallengeView。
 */
public class MainView extends BaseView {

    private final UserDAO userDAO = new UserDAO();
    private final VocabService vocabService = new VocabService();
    private final StudyService studyService = new StudyService();
    private final StudyView studyView;
    private final ChallengeView challengeView;
    private User currentUser;

    public MainView(Scanner scanner) {
        super(scanner);
        this.studyView = new StudyView(scanner);
        this.challengeView = new ChallengeView(scanner);
    }

    // ==================== 啟動 ====================

    /** 應用程式入口：登入 → 主選單 → 登出後回到登入畫面 */
    public void start() {
        printBanner();

        while (true) {
            // 登入/註冊迴圈
            while (currentUser == null) {
                System.out.println("\n[1] 登入  [2] 註冊  [0] 離開");
                System.out.print("> ");
                switch (readLine()) {
                    case "1" -> login();
                    case "2" -> register();
                    case "0" -> { System.out.println("👋 再見！"); return; }
                    default -> System.out.println("❌ 無效選項");
                }
            }

            challengeView.remindUnfinished(currentUser);
            mainMenu();
        }
    }

    // ==================== 登入/註冊 ====================

    private void login() {
        System.out.print("帳號: ");
        String username = readLine();
        System.out.print("密碼: ");
        String password = readLine();

        // 簡易密碼 hash（教學用，正式環境請用 BCrypt）
        String hash = Integer.toHexString(password.hashCode());

        currentUser = userDAO.login(username, hash);
        if (currentUser == null) {
            System.out.println("❌ 帳號或密碼錯誤！");
        } else {
            System.out.println("✅ 歡迎回來，" + currentUser.getUsername() + "！");
        }
    }

    private void register() {
        System.out.print("帳號（3~30 字元）: ");
        String username = readLine();
        if (username.length() < 3 || username.length() > 30) {
            System.out.println("❌ 帳號長度必須在 3~30 字元之間");
            return;
        }
        System.out.print("密碼: ");
        String password = readLine();
        if (password.length() < 4) {
            System.out.println("❌ 密碼至少 4 個字元");
            return;
        }

        String hash = Integer.toHexString(password.hashCode());
        int id = userDAO.register(username, hash);
        if (id > 0) {
            System.out.println("✅ 註冊成功！請重新登入。");
        }
    }

    // ==================== 主選單 ====================

    private void mainMenu() {
        while (true) {
            System.out.println("\n═══════════ 主選單（" + currentUser.getUsername() + "）═══════════");
            System.out.println("[1] 📖 瀏覽單字");
            System.out.println("[2] 🔍 搜尋單字");
            System.out.println("[3] ✏️  背單字");
            System.out.println("[4] 📝 挑戰模式");
            System.out.println("[5] 📕 錯題本");
            System.out.println("[6] 📊 學習統計");
            System.out.println("[0] 🚪 登出");
            System.out.print("> ");

            switch (readLine()) {
                case "1" -> browseVocab();
                case "2" -> searchVocab();
                case "3" -> studyView.study(currentUser);
                case "4" -> challengeView.menu(currentUser);
                case "5" -> studyView.wrongBook(currentUser, challengeView);
                case "6" -> showStats();
                case "0" -> {
                    System.out.println("👋 已登出");
                    currentUser = null;
                    return;
                }
                default -> System.out.println("❌ 無效選項");
            }
        }
    }

    // ==================== 瀏覽單字 ====================

    /** 選等級 → 分頁瀏覽 */
    private void browseVocab() {
        Map<Level, Integer> counts = vocabService.getLevelCounts();
        Map<Level, String> labels = new LinkedHashMap<>();
        counts.forEach((lv, n) -> labels.put(lv, n + " 個"));
        int all = counts.values().stream().mapToInt(Integer::intValue).sum();

        LevelChoice choice = chooseLevel("選擇等級", labels, all + " 個");
        if (!choice.cancelled()) showPages(choice.level());
    }

    /** 分頁顯示：n 下一頁、p 上一頁、輸入數字跳頁、q 返回 */
    private void showPages(Level level) {
        String title = (level == null) ? "全部等級" : level.getDisplayName();
        int totalPages = vocabService.getTotalPages(level);
        int page = 1;

        while (true) {
            List<Vocab> list = vocabService.getPage(level, page);
            int startNo = (page - 1) * VocabService.PAGE_SIZE;

            System.out.printf("%n── %s　第 %d / %d 頁 ──%n", title, page, totalPages);
            for (int i = 0; i < list.size(); i++) {
                System.out.printf("%5d. %s%n", startNo + i + 1, list.get(i).display());
            }
            System.out.println("[n] 下一頁  [p] 上一頁  [數字] 跳到第幾頁  [q] 返回");
            System.out.print("> ");

            String input = readLine().toLowerCase();
            switch (input) {
                case "n", "" -> {
                    if (page < totalPages) page++;
                    else System.out.println("📄 已經是最後一頁");
                }
                case "p" -> {
                    if (page > 1) page--;
                    else System.out.println("📄 已經是第一頁");
                }
                case "q", "0" -> { return; }
                default -> {
                    try {
                        page = vocabService.clampPage(level, Integer.parseInt(input));
                    } catch (NumberFormatException e) {
                        System.out.println("❌ 無效指令");
                    }
                }
            }
        }
    }

    // ==================== 搜尋單字 ====================

    /** 用日文、讀音或中文意思搜尋 */
    private void searchVocab() {
        System.out.print("\n輸入關鍵字（日文 / 讀音 / 中文 / 英文）: ");
        String keyword = readLine();
        if (keyword.isBlank()) {
            System.out.println("❌ 關鍵字不能空白");
            return;
        }

        List<Vocab> results = vocabService.search(keyword);
        if (results.isEmpty()) {
            System.out.println("📭 找不到「" + keyword + "」相關的單字");
            return;
        }

        System.out.printf("%n── 搜尋「%s」：%d 筆%s ──%n", keyword, results.size(),
                results.size() >= VocabService.SEARCH_LIMIT ? "（只顯示前 " + VocabService.SEARCH_LIMIT + " 筆）" : "");
        results.forEach(v -> System.out.println("  " + v.display()));
    }

    // ==================== 學習統計 ====================

    private void showStats() {
        Map<Level, Integer> total = studyService.getLevelCounts();
        Map<Level, Integer> done = studyService.getMemorizedCounts(currentUser.getId());

        System.out.println("\n═══════════ 📊 學習統計 ═══════════");
        System.out.println("【背單字進度】");
        int allTotal = 0, allDone = 0;
        for (Level lv : Level.values()) {
            int t = total.get(lv), d = done.get(lv);
            allTotal += t;
            allDone += d;
            System.out.printf("  %s  %s  %4d / %d%n", lv, progressBar(StudyService.percent(d, t)), d, t);
        }
        System.out.printf("  合計 %s  %4d / %d%n", progressBar(StudyService.percent(allDone, allTotal)), allDone, allTotal);

        int[] stats = studyService.getChallengeStats(currentUser.getId());
        System.out.println("\n【挑戰成績】（只算已完成的挑戰）");
        if (stats[0] == 0) {
            System.out.println("  還沒有完成過挑戰");
        } else {
            System.out.printf("  完成 %d 場，共 %d 題，答對 %d 題%n", stats[0], stats[1], stats[2]);
            System.out.printf("  平均正確率 %s%n", progressBar(StudyService.percent(stats[2], stats[1])));
        }
    }

    // ==================== 工具方法 ====================

    private void printBanner() {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║         🇯🇵 日文單字學習系統 🇯🇵          ║");
        System.out.println("║        JLPT N5・N4・N3・N2・N1          ║");
        System.out.println("╚════════════════════════════════════════╝");
    }
}
