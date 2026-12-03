package com.template.model;

import com.template.model.enums.ChallengeMode;
import com.template.model.enums.ChallengeStatus;
import com.template.model.enums.Level;
import java.time.LocalDateTime;

/**
 * 一場挑戰
 *
 * 📝 對應資料表：challenges
 */
public class Challenge {
    private int id;
    private int userId;
    private Level level;              // null = N3〜N1 混合
    private ChallengeMode mode;       // 基本 / 進階
    private int total;                // 總題數
    private int correct;              // 答對題數
    private int answered;             // 已作答題數（不是資料表欄位，查詢時從 challenge_answers 算出來）
    private ChallengeStatus status;
    private int elapsedSeconds;       // 已用秒數（暫停後接著計時）
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt; // null = 尚未結束

    public Challenge(int id, int userId, Level level, ChallengeMode mode, int total, int correct, int answered,
                     ChallengeStatus status, int elapsedSeconds,
                     LocalDateTime startedAt, LocalDateTime finishedAt) {
        this.id = id;
        this.userId = userId;
        this.level = level;
        this.mode = mode;
        this.total = total;
        this.correct = correct;
        this.answered = answered;
        this.status = status;
        this.elapsedSeconds = elapsedSeconds;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    // === 業務方法 ===

    /** 範圍顯示文字，例如「N3」或「N3〜N1 混合」 */
    public String getLevelText() {
        return level == null ? "N3〜N1 混合" : level.name();
    }

    /** 正確率（0〜100），一題都沒答時回傳 0 */
    public int getAccuracy() {
        return answered == 0 ? 0 : Math.round(correct * 100f / answered);
    }

    /** 把秒數轉成 mm:ss */
    public static String formatSeconds(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    // === Getter ===

    public int getId() { return id; }
    public int getUserId() { return userId; }
    public Level getLevel() { return level; }
    public ChallengeMode getMode() { return mode; }
    public int getTotal() { return total; }
    public int getCorrect() { return correct; }
    public int getAnswered() { return answered; }
    public ChallengeStatus getStatus() { return status; }
    public int getElapsedSeconds() { return elapsedSeconds; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
}
