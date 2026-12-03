package com.template.view;

import com.template.model.Challenge;
import com.template.model.ChallengeQuestion;
import com.template.model.User;
import com.template.model.Vocab;
import com.template.model.enums.AnswerResult;
import com.template.model.enums.ChallengeMode;
import com.template.service.ChallengeService;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

/**
 * 挑戰模式畫面：開始 / 作答 / 暫停 / 繼續 / 放棄 / 紀錄
 */
public class ChallengeView extends BaseView {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MM/dd HH:mm");
    private static final int DEFAULT_QUESTIONS = 10;

    private final ChallengeService challengeService = new ChallengeService();

    public ChallengeView(Scanner scanner) {
        super(scanner);
    }

    // ==================== 選單 ====================

    public void menu(User user) {
        while (true) {
            Challenge unfinished = challengeService.getUnfinished(user.getId());

            System.out.println("\n═══════════ 📝 挑戰模式 ═══════════");
            System.out.println("[1] 開始新挑戰");
            if (unfinished != null) {
                System.out.println("[2] 繼續未完成的挑戰（" + describeProgress(unfinished) + "）");
            }
            System.out.println("[3] 挑戰紀錄");
            System.out.println("[0] 返回");
            System.out.print("> ");

            switch (readLine()) {
                case "1" -> startRandom(user);
                case "2" -> {
                    if (unfinished != null) play(user, unfinished);
                    else System.out.println("❌ 無效選項");
                }
                case "3" -> showHistory(user);
                case "0" -> { return; }
                default -> System.out.println("❌ 無效選項");
            }
        }
    }

    /** 登入時提醒：有未完成的挑戰就問要不要繼續 */
    public void remindUnfinished(User user) {
        Challenge c = challengeService.getUnfinished(user.getId());
        if (c == null) return;
        System.out.println("\n⏸️  你有一場未完成的挑戰：" + describeProgress(c));
        if (confirm("要現在繼續嗎？")) play(user, c);
    }

    // ==================== 開始挑戰 ====================

    private void startRandom(User user) {
        if (!handleUnfinishedBeforeNew(user)) return;

        LevelChoice choice = chooseLevel("挑戰範圍", null, null);
        if (choice.cancelled()) return;

        ChallengeMode mode = askMode();
        if (mode == null) return;

        int count = askQuestionCount();
        if (count < 0) return;

        Challenge c = challengeService.startRandom(user.getId(), choice.level(), mode, count);
        if (c == null) {
            System.out.println("❌ 建立挑戰失敗");
            return;
        }
        play(user, c);
    }

    /** 用錯題本的字開始挑戰（StudyView 的錯題本會呼叫這個） */
    public void startFromWrongWords(User user) {
        if (!handleUnfinishedBeforeNew(user)) return;

        ChallengeMode mode = askMode();
        if (mode == null) return;

        int count = askQuestionCount();
        if (count < 0) return;

        Challenge c = challengeService.startFromWrongWords(user.getId(), mode, count);
        if (c == null) {
            System.out.println("📭 錯題本是空的，先去挑戰累積一些吧！");
            return;
        }
        if (c.getTotal() < count) {
            System.out.println("ℹ️  錯題只有 " + c.getTotal() + " 個，這場就考 " + c.getTotal() + " 題");
        }
        play(user, c);
    }

    /**
     * 開新挑戰前，如果還有未完成的，讓使用者選擇繼續或放棄
     * @return true = 可以開新的挑戰；false = 不要開（使用者選了繼續或返回）
     */
    private boolean handleUnfinishedBeforeNew(User user) {
        Challenge old = challengeService.getUnfinished(user.getId());
        if (old == null) return true;

        System.out.println("\n⚠️  你還有一場未完成的挑戰：" + describeProgress(old));
        System.out.println("[1] 繼續那一場  [2] 放棄它，開新的  [0] 返回");
        System.out.print("> ");
        switch (readLine()) {
            case "1" -> { play(user, old); return false; }
            case "2" -> {
                challengeService.abandon(old.getId(), old.getElapsedSeconds());
                System.out.println("🗑️  已放棄舊的挑戰");
                return true;
            }
            default -> { return false; }
        }
    }

    /** 選題型；Enter = 基本；0 = 返回（回傳 null） */
    private ChallengeMode askMode() {
        ChallengeMode[] modes = ChallengeMode.values();
        while (true) {
            System.out.println("\n── 題型 ──");
            for (int i = 0; i < modes.length; i++) {
                System.out.printf("[%d] %s：%s%n", i + 1, modes[i].getDisplayName(), modes[i].getDescription());
            }
            System.out.println("[0] 返回");
            System.out.print("（Enter = 基本）> ");
            String in = readLine();
            if (in.isEmpty()) return ChallengeMode.BASIC;
            if (in.equals("0")) return null;
            try {
                int n = Integer.parseInt(in);
                if (n >= 1 && n <= modes.length) return modes[n - 1];
            } catch (NumberFormatException ignored) { }
            System.out.println("❌ 無效選項");
        }
    }

    /** 問題數；Enter = 預設 10 題；輸入 0 = 返回（回傳 -1） */
    private int askQuestionCount() {
        while (true) {
            System.out.printf("題數（%d〜%d，Enter = %d，0 = 返回）: ",
                    ChallengeService.MIN_QUESTIONS, ChallengeService.MAX_QUESTIONS, DEFAULT_QUESTIONS);
            String in = readLine();
            if (in.isEmpty()) return DEFAULT_QUESTIONS;
            if (in.equals("0")) return -1;
            try {
                int n = Integer.parseInt(in);
                String error = challengeService.validateCount(n);
                if (error == null) return n;
                System.out.println("❌ " + error);
            } catch (NumberFormatException e) {
                System.out.println("❌ 請輸入數字");
            }
        }
    }

    // ==================== 作答 ====================

    /** 從第一個還沒作答的題目開始考；計時接著上次的秒數繼續 */
    private void play(User user, Challenge challenge) {
        challengeService.resume(challenge.getId());
        List<ChallengeQuestion> questions = challengeService.getQuestions(challenge.getId());
        Timer timer = new Timer(challenge.getElapsedSeconds());
        int correct = challenge.getCorrect();
        int total = questions.size();

        if (challenge.getAnswered() > 0) {
            System.out.printf("%n▶️  繼續挑戰：從第 %d 題開始，已用 %s%n",
                    challenge.getAnswered() + 1, Challenge.formatSeconds(challenge.getElapsedSeconds()));
        }

        for (ChallengeQuestion q : questions) {
            if (q.isAnswered()) continue;

            Vocab v = q.getVocab();
            ChallengeService.Choices choices = challengeService.buildChoices(v);
            List<String> options = choices.options();

            System.out.printf("%n── 第 %d / %d 題　⏱ %s　✅ %d ──%n",
                    q.getQuestionNo(), total, Challenge.formatSeconds(timer.elapsed()), correct);
            System.out.println("   " + questionText(challenge.getMode(), v) + "   的意思是？");
            for (int i = 0; i < options.size(); i++) {
                System.out.printf("   [%d] %s%n", i + 1, options.get(i));
            }
            System.out.println("   [s] 跳過  [p] 暫停離開  [q] 放棄");

            AnswerResult result = null;
            while (result == null) {
                System.out.print("> ");
                String in = readLine().toLowerCase();
                switch (in) {
                    case "s" -> result = AnswerResult.SKIPPED;
                    case "p", "0" -> {
                        challengeService.pause(challenge.getId(), timer.elapsed());
                        System.out.printf("⏸️  已暫停（已用 %s），下次會從第 %d 題繼續%n",
                                Challenge.formatSeconds(timer.elapsed()), q.getQuestionNo());
                        return;
                    }
                    case "q" -> {
                        if (confirm("確定要放棄這場挑戰嗎？放棄後不能再繼續")) {
                            challengeService.abandon(challenge.getId(), timer.elapsed());
                            System.out.println("🗑️  已放棄");
                            return;
                        }
                        System.out.println("繼續作答：");
                    }
                    default -> {
                        try {
                            int pick = Integer.parseInt(in) - 1;
                            if (pick >= 0 && pick < options.size()) {
                                result = (pick == choices.correctIndex()) ? AnswerResult.CORRECT : AnswerResult.WRONG;
                            } else {
                                System.out.println("❌ 請輸入 1〜" + options.size() + "、s、p 或 q");
                            }
                        } catch (NumberFormatException e) {
                            System.out.println("❌ 請輸入 1〜" + options.size() + "、s、p 或 q");
                        }
                    }
                }
            }

            if (!challengeService.submitAnswer(user.getId(), q, result, timer.elapsed())) {
                challengeService.pause(challenge.getId(), timer.elapsed());
                System.out.println("❌ 儲存作答失敗，已暫停挑戰，請稍後再繼續");
                return;
            }

            if (result == AnswerResult.CORRECT) {
                correct++;
                System.out.print("✅ 答對了！");
            } else {
                System.out.print(result.getDisplayName() + "　");
            }
            // 公布答案：進階模式這時才看得到漢字
            System.out.println(answerText(v));
        }

        challengeService.finish(challenge.getId(), timer.elapsed());
        showResult(challenge.getId());
    }

    /** 挑戰結束畫面：分數、時間、答錯的字 */
    private void showResult(int challengeId) {
        Challenge c = challengeService.getById(challengeId);
        List<ChallengeQuestion> questions = challengeService.getQuestions(challengeId);

        System.out.println("\n╔══════════ 🏁 挑戰完成 ══════════╗");
        System.out.printf("  範圍：%s（%s）%n", c.getLevelText(), c.getMode().getDisplayName());
        System.out.printf("  得分：%d / %d（%d%%）%n", c.getCorrect(), c.getTotal(), c.getAccuracy());
        System.out.printf("  用時：%s%n", Challenge.formatSeconds(c.getElapsedSeconds()));
        System.out.println("╚═════════════════════════════════╝");

        List<ChallengeQuestion> missed = questions.stream()
                .filter(q -> q.getResult() != AnswerResult.CORRECT).toList();
        if (missed.isEmpty()) {
            System.out.println("🎉 全對！太厲害了！");
        } else {
            System.out.println("要複習的字（已加入錯題本）：");
            missed.forEach(q -> System.out.println("  " + q.getResult().getDisplayName() + "  " + q.getVocab().display()));
        }
    }

    // ==================== 紀錄 ====================

    private void showHistory(User user) {
        List<Challenge> list = challengeService.getHistory(user.getId());
        if (list.isEmpty()) {
            System.out.println("\n📭 還沒有挑戰紀錄");
            return;
        }
        System.out.println("\n── 最近 " + list.size() + " 場挑戰 ──");
        for (Challenge c : list) {
            System.out.printf("  %s  %-10s %s  %2d 題  答對 %2d（%3d%%）  ⏱ %s  %s%n",
                    c.getStartedAt().format(TIME_FMT), c.getLevelText(), c.getMode().getDisplayName(), c.getTotal(),
                    c.getCorrect(), c.getAccuracy(), Challenge.formatSeconds(c.getElapsedSeconds()),
                    c.getStatus().getDisplayName());
        }
    }

    // ==================== 工具 ====================

    /** 題目要秀的文字：基本 = 作法（さほう）；進階 = さほう（不給漢字） */
    private String questionText(ChallengeMode mode, Vocab v) {
        boolean hasReading = v.getReading() != null && !v.getReading().isBlank();
        if (mode == ChallengeMode.ADVANCED && hasReading) {
            return v.getReading();
        }
        String reading = (!hasReading || v.getReading().equals(v.getWord())) ? "" : "（" + v.getReading() + "）";
        return v.getWord() + reading;
    }

    /** 公布答案，例如「作法（さほう）＝禮儀、禮節、做法」 */
    private String answerText(Vocab v) {
        boolean showReading = v.getReading() != null && !v.getReading().isBlank() && !v.getReading().equals(v.getWord());
        return v.getWord() + (showReading ? "（" + v.getReading() + "）" : "") + "＝" + v.getDisplayMeaning();
    }

    /** 例如「N3・進階，第 4 / 10 題，已用 01:23」 */
    private String describeProgress(Challenge c) {
        return String.format("%s・%s，第 %d / %d 題，已用 %s",
                c.getLevelText(), c.getMode().getDisplayName(), Math.min(c.getAnswered() + 1, c.getTotal()), c.getTotal(),
                Challenge.formatSeconds(c.getElapsedSeconds()));
    }

    /** 計時器：上次累計的秒數 + 這次開始到現在的秒數 */
    private static class Timer {
        private final int baseSeconds;
        private final long startMillis = System.currentTimeMillis();

        Timer(int baseSeconds) { this.baseSeconds = baseSeconds; }

        int elapsed() {
            return baseSeconds + (int) ((System.currentTimeMillis() - startMillis) / 1000);
        }
    }
}
