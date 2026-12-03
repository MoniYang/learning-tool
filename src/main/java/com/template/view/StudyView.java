package com.template.view;

import com.template.model.User;
import com.template.model.Vocab;
import com.template.model.WrongWord;
import com.template.model.enums.Level;
import com.template.service.StudyService;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

/**
 * 背單字（一般模式）與錯題本畫面
 */
public class StudyView extends BaseView {

    private final StudyService studyService = new StudyService();

    public StudyView(Scanner scanner) {
        super(scanner);
    }

    // ==================== 背單字 ====================

    /** 字卡模式：看日文 → 按 Enter 看意思 → y 背起來了 / n 還沒 / q 結束 */
    public void study(User user) {
        Map<Level, Integer> total = studyService.getLevelCounts();
        Map<Level, Integer> done = studyService.getMemorizedCounts(user.getId());
        Map<Level, String> labels = new LinkedHashMap<>();
        int allTotal = 0, allDone = 0;
        for (Level lv : Level.values()) {
            labels.put(lv, "已背 " + done.get(lv) + " / " + total.get(lv));
            allTotal += total.get(lv);
            allDone += done.get(lv);
        }

        LevelChoice choice = chooseLevel("背單字：選擇等級", labels, "已背 " + allDone + " / " + allTotal);
        if (choice.cancelled()) return;
        Level level = choice.level();

        Set<Integer> skipped = new HashSet<>();   // 這次按「還沒」的字，本輪不再出現
        int learned = 0;

        while (true) {
            List<Vocab> batch = studyService.getNextBatch(user.getId(), level, skipped);
            if (batch.isEmpty()) {
                System.out.println(skipped.isEmpty()
                        ? "\n🎉 這個範圍的單字全部背完了！"
                        : "\n📭 這輪的字都看過了，剩下的是你按「還沒」的字，下次再來複習吧！");
                break;
            }

            for (Vocab v : batch) {
                System.out.println("\n┌──────────────────────────────");
                System.out.printf("│ [%s]  %s%n", v.getLevel(), v.getWord());
                System.out.println("└──────────────────────────────");
                System.out.print("（按 Enter 看答案，q 結束）");
                if ("q".equalsIgnoreCase(readLine())) {
                    printStudySummary(learned);
                    return;
                }

                String reading = (v.getReading() == null || v.getReading().equals(v.getWord())) ? "" : v.getReading();
                if (!reading.isEmpty()) System.out.println("  讀音：" + reading);
                System.out.println("  意思：" + v.getDisplayMeaning());

                while (true) {
                    System.out.print("[y] 背起來了  [n] 還沒  [q] 結束 > ");
                    String in = readLine().toLowerCase();
                    if (in.equals("y")) {
                        if (studyService.markMemorized(user.getId(), v.getId())) {
                            learned++;
                            System.out.println("  ✅ 已標記");
                        }
                        break;
                    } else if (in.equals("n")) {
                        skipped.add(v.getId());
                        break;
                    } else if (in.equals("q") || in.equals("0")) {
                        printStudySummary(learned);
                        return;
                    }
                    System.out.println("  ❌ 請輸入 y / n / q");
                }
            }
        }
        printStudySummary(learned);
    }

    private void printStudySummary(int learned) {
        System.out.println("\n📘 這次背了 " + learned + " 個字，辛苦了！");
    }

    // ==================== 錯題本 ====================

    /** 錯題本選單；選「用錯題挑戰」時交給 ChallengeView */
    public void wrongBook(User user, ChallengeView challengeView) {
        while (true) {
            System.out.println("\n═══════════ 📕 錯題本 ═══════════");
            System.out.println("[1] 最常答錯的字");
            System.out.println("[2] 近 " + StudyService.RECENT_DAYS + " 天答錯的字");
            System.out.println("[3] 用錯題開始挑戰");
            System.out.println("[0] 返回");
            System.out.print("> ");

            switch (readLine()) {
                case "1" -> showMostWrong(user);
                case "2" -> showRecentWrong(user);
                case "3" -> challengeView.startFromWrongWords(user);
                case "0" -> { return; }
                default -> System.out.println("❌ 無效選項");
            }
        }
    }

    private void showMostWrong(User user) {
        List<WrongWord> list = studyService.getMostWrong(user.getId());
        if (list.isEmpty()) {
            System.out.println("\n📭 還沒有答錯的字，去挑戰看看吧！");
            return;
        }
        System.out.println("\n── 最常答錯的字（前 " + list.size() + " 個）──");
        for (int i = 0; i < list.size(); i++) {
            System.out.printf("%3d. %s%n", i + 1, list.get(i).display());
        }
    }

    private void showRecentWrong(User user) {
        List<Vocab> list = studyService.getRecentWrong(user.getId());
        if (list.isEmpty()) {
            System.out.println("\n📭 最近 " + StudyService.RECENT_DAYS + " 天沒有答錯的字 👍");
            return;
        }
        System.out.println("\n── 近 " + StudyService.RECENT_DAYS + " 天答錯的字（" + list.size() + " 個）──");
        for (int i = 0; i < list.size(); i++) {
            System.out.printf("%3d. %s%n", i + 1, list.get(i).display());
        }
    }
}
