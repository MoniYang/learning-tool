package com.template;

import com.template.config.DatabaseConfig;
import com.template.service.VocabImportService;
import com.template.view.MainView;
import java.util.List;
import java.util.Scanner;

/**
 * 程式入口
 *
 * 📝 同學只要改 Banner 和 package 名稱就好，
 *    這個 Main 結構可以直接沿用。
 *
 * 編譯指令（Mac/Linux）：
 *   javac -cp "lib/*" -d out -encoding UTF-8 src/main/java/com/template/**\/*.java
 *
 * 執行指令：
 *   java -cp "out:lib/*" com.template.Main         (Mac/Linux)
 *   java -cp "out;lib\*" com.template.Main          (Windows)
 *
 * 或直接用：
 *   ./run.sh       (Mac/Linux)
 *   run.bat        (Windows)
 */
public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        try {
            // Step 1: 測試資料庫連線
            System.out.print("正在連線資料庫...");
            if (DatabaseConfig.testConnection()) {
                System.out.println(" ✅ 成功！");
            } else {
                System.out.println(" ❌ 失敗！");
                System.out.println("請確認：");
                System.out.println("  1. PostgreSQL 是否啟動");
                System.out.println("  2. DatabaseConfig.java 中的帳密是否正確");
                System.out.println("  3. 是否已執行 sql/schema.sql 建立資料表");
                return;
            }

            // Step 2: 從 data/vocab/*.csv 同步單字到資料庫
            syncVocab();
            System.out.println();

            // Step 3: 啟動主畫面
            MainView mainView = new MainView(scanner);
            mainView.start();

        } catch (Exception e) {
            System.err.println("❌ 發生未預期的錯誤: " + e.getMessage());
            e.printStackTrace();
        } finally {
            scanner.close();
            System.out.println("\n程式結束。");
        }
    }

    /** 啟動時同步單字 CSV；只有有變動或有錯誤時才印細節 */
    private static void syncVocab() {
        System.out.print("正在同步單字資料...");
        List<VocabImportService.LevelResult> results =
                new VocabImportService().syncAll(VocabImportService.DEFAULT_DIR);

        if (results.isEmpty()) {
            System.out.println(" ⚠️  找不到 " + VocabImportService.DEFAULT_DIR.toAbsolutePath()
                    + "，略過（請從專案根目錄執行程式）");
            return;
        }

        int total = results.stream().filter(r -> !r.skipped()).mapToInt(VocabImportService.LevelResult::total).sum();
        boolean anyChange = results.stream().anyMatch(VocabImportService.LevelResult::changed);
        boolean anySkip = results.stream().anyMatch(VocabImportService.LevelResult::skipped);
        System.out.println(anyChange || anySkip ? "" : " ✅ 已是最新（共 " + total + " 個單字）");

        for (VocabImportService.LevelResult r : results) {
            if (r.skipped()) {
                System.out.println("  ⚠️  " + r.level() + "：" + r.error());
            } else if (r.changed()) {
                System.out.printf("  ✅ %s：新增 %d、更新 %d、刪除 %d（共 %d 個）%n",
                        r.level(), r.inserted(), r.updated(), r.deleted(), r.total());
            }
        }
    }
}
