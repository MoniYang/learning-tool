package com.template.view;

import com.template.model.enums.Level;
import java.util.Map;
import java.util.Scanner;

/**
 * 所有畫面共用的輸入工具
 */
public abstract class BaseView {

    protected final Scanner scanner;

    protected BaseView(Scanner scanner) {
        this.scanner = scanner;
    }

    /** 選等級的結果：cancelled = 使用者選了返回；level = null 代表全部等級 */
    protected record LevelChoice(boolean cancelled, Level level) {}

    /**
     * 顯示等級選單並讓使用者選
     * @param counts 每個等級旁邊要顯示的文字，例如「2140 個」；傳 null 就不顯示
     * @param allText 「全部等級」那一項旁邊的文字；傳 null 就不顯示
     */
    protected LevelChoice chooseLevel(String title, Map<Level, String> counts, String allText) {
        Level[] levels = Level.values();
        while (true) {
            System.out.println("\n── " + title + " ──");
            for (int i = 0; i < levels.length; i++) {
                String extra = (counts == null) ? "" : "（" + counts.get(levels[i]) + "）";
                System.out.printf("[%d] %s%s%n", i + 1, levels[i].getDisplayName(), extra);
            }
            System.out.printf("[%d] 全部等級%s%n", levels.length + 1, allText == null ? "" : "（" + allText + "）");
            System.out.println("[0] 返回");
            System.out.print("> ");

            int choice = readInt();
            if (choice == 0) return new LevelChoice(true, null);
            if (choice >= 1 && choice <= levels.length) return new LevelChoice(false, levels[choice - 1]);
            if (choice == levels.length + 1) return new LevelChoice(false, null);
            System.out.println("❌ 無效選項");
        }
    }

    /** 問 y/n，輸入 y 才回傳 true */
    protected boolean confirm(String question) {
        System.out.print(question + " (y/n): ");
        return "y".equalsIgnoreCase(readLine());
    }

    /** 進度條，例如 ██████░░░░ 60% */
    protected static String progressBar(int percent) {
        int filled = Math.max(0, Math.min(10, Math.round(percent / 10f)));
        return "█".repeat(filled) + "░".repeat(10 - filled) + " " + percent + "%";
    }

    /** 讀取一行輸入（去除前後空白）；輸入結束（例如 Ctrl+D）時回傳 "0" 讓選單能離開 */
    protected String readLine() {
        if (!scanner.hasNextLine()) return "0";
        return scanner.nextLine().trim();
    }

    /** 讀取整數（輸入錯誤回傳 -1） */
    protected int readInt() {
        try {
            return Integer.parseInt(readLine());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
