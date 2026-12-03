# 🇯🇵 日文單字學習系統

> JLPT N3〜N1 單字學習 CLI 程式（Java + JDBC + PostgreSQL）
> 收錄 6650 個單字，提供瀏覽、搜尋、背單字、選擇題挑戰（可暫停續做）、錯題本與學習統計。

## 🏗️ 專案架構

```
learning-tool/
├── src/main/java/com/template/
│   ├── Main.java                      ← 程式入口
│   ├── config/
│   │   └── DatabaseConfig.java        ← JDBC 連線設定
│   ├── model/
│   │   ├── enums/
│   │   │   ├── Level.java             ← JLPT 等級 N3 / N2 / N1
│   │   │   ├── ChallengeMode.java     ← 挑戰題型（基本 / 進階）
│   │   │   ├── ChallengeStatus.java   ← 挑戰狀態（作答中 / 暫停 / 完成 / 放棄）
│   │   │   └── AnswerResult.java      ← 作答結果（答對 / 答錯 / 跳過）
│   │   ├── User.java                  ← 使用者
│   │   ├── Vocab.java                 ← 單字
│   │   ├── Challenge.java             ← 一場挑戰
│   │   ├── ChallengeQuestion.java     ← 挑戰中的一題
│   │   └── WrongWord.java             ← 錯題本的一筆
│   ├── dao/
│   │   ├── UserDAO.java               ← users
│   │   ├── VocabDAO.java              ← vocab
│   │   ├── UserVocabDAO.java          ← user_vocab（背誦狀態、錯題）
│   │   └── ChallengeDAO.java          ← challenges + challenge_answers（交易）
│   ├── service/
│   │   ├── VocabService.java          ← 瀏覽分頁、搜尋
│   │   ├── StudyService.java          ← 背單字、錯題本、統計
│   │   └── ChallengeService.java      ← 出題、作答、暫停 / 繼續 / 放棄
│   └── view/
│       ├── BaseView.java              ← 共用輸入工具
│       ├── MainView.java              ← 登入、主選單、瀏覽、搜尋、統計
│       ├── StudyView.java             ← 背單字、錯題本
│       └── ChallengeView.java         ← 挑戰模式
├── sql/
│   ├── schema.sql                     ← 建表 + 測試帳號
│   └── seed_vocab.sql                 ← 單字資料（N3〜N1 共 6650 筆）
├── run.sh                             ← Mac/Linux 一鍵執行
└── run.bat                            ← Windows 一鍵執行
```

## ✨ 功能

| 選單 | 功能 | 用到的資料表 |
|------|------|------|
| 📖 瀏覽單字 | 依等級分頁瀏覽（n / p / 跳頁） | vocab |
| 🔍 搜尋單字 | 用日文、讀音或中文搜尋 | vocab |
| ✏️ 背單字 | 字卡模式：看日文 → 看答案 → 標記「背起來了」，只出還沒背的字 | vocab、user_vocab |
| 📝 挑戰模式 | 選等級、題型與題數，四選一選擇題，計時；可暫停離開、下次登入從同一題接著計時。題型：**基本**＝看單字＋讀音選意思；**進階**＝只看讀音選意思（不給漢字，沒辦法靠中文猜），答完才公布漢字 | challenges、challenge_answers、user_vocab |
| 📕 錯題本 | 最常答錯的字、近 7 天答錯的字、用錯題再挑戰一次 | user_vocab、challenge_answers |
| 📊 學習統計 | 各等級背誦進度、挑戰場數與平均正確率 | 全部 |

## 🚀 如何使用

### 1. 建立資料庫

```bash
# 建立 PostgreSQL 資料庫（Docker 方式）
# （帳號密碼、port 要和 DatabaseConfig.java 一致）
docker run -d --name learning_tool -p 5431:5432 \
  -e POSTGRES_PASSWORD=learning_tool \
  postgres:16

# 匯入資料表 + 測試帳號（電腦沒裝 psql 的話，用 docker exec 借容器裡的）
docker exec -i learning_tool psql -U postgres -d postgres < sql/schema.sql

# 匯入單字資料（要在 schema.sql 之後）
docker exec -i learning_tool psql -U postgres -d postgres < sql/seed_vocab.sql
```

### 2. 編譯 & 執行

```bash
chmod +x run.sh
./run.sh
```

### 3. 測試帳號

| 帳號 | 密碼 | 角色 |
|------|------|------|
| admin | Aa1234 | 管理者 |
| demo | Aa1234 | 一般使用者 |

## 📐 架構說明

```
View（畫面）  →  Service（邏輯）  →  DAO（資料庫）  →  PostgreSQL
  ↑ Scanner         ↑ 驗證/判斷         ↑ SQL/JDBC
  ↓ println         ↓ 回傳結果         ↓ 回傳 Model
```

### 各層職責

| 層 | 職責 | 可以做 | 不能做 |
|----|------|--------|--------|
| **View** | 使用者互動 | Scanner / println / 選單 | 寫 SQL |
| **Service** | 業務邏輯 | 驗證 / 計算 / 呼叫 DAO | 碰 Scanner |
| **DAO** | 資料存取 | SQL / JDBC / 回傳 Model | 業務判斷 |
| **Model** | 資料結構 | 屬性 / Getter / 業務方法 | 碰資料庫 |

## 📊 類別圖（Mermaid）

```mermaid
classDiagram
    class User {
        -int id
        -String username
        -String role
        +isAdmin() boolean
    }
    class Vocab {
        -int id
        -String word
        -String reading
        -String meaningZh
        -Level level
        +display() String
    }
    class Challenge {
        -int id
        -Level level
        -ChallengeMode mode
        -int total
        -int correct
        -ChallengeStatus status
        -int elapsedSeconds
        +getAccuracy() int
    }
    class ChallengeQuestion {
        -int questionNo
        -Vocab vocab
        -AnswerResult result
        +isAnswered() boolean
    }
    class WrongWord {
        -Vocab vocab
        -int correctCount
        -int wrongCount
    }
    class Level {
        <<enumeration>>
        N3
        N2
        N1
    }
    class ChallengeMode {
        <<enumeration>>
        BASIC
        ADVANCED
    }
    class ChallengeStatus {
        <<enumeration>>
        IN_PROGRESS
        PAUSED
        FINISHED
        ABANDONED
    }
    class AnswerResult {
        <<enumeration>>
        CORRECT
        WRONG
        SKIPPED
    }
    class VocabDAO {
        +findByLevel() List~Vocab~
        +findRandom() List~Vocab~
        +search() List~Vocab~
        +findNotMemorized() List~Vocab~
        +findDistractors() List~String~
    }
    class UserVocabDAO {
        +markMemorized() boolean
        +countMemorizedByLevel() Map
        +findMostWrong() List~WrongWord~
        +findRecentWrong() List~Vocab~
    }
    class ChallengeDAO {
        +create() int
        +findUnfinished() Challenge
        +findQuestions() List~ChallengeQuestion~
        +recordAnswer() boolean
        +pause() boolean
        +finish() boolean
        +abandon() boolean
    }
    class VocabService
    class StudyService
    class ChallengeService {
        +startRandom() Challenge
        +startFromWrongWords() Challenge
        +buildChoices() Choices
        +submitAnswer() boolean
    }
    class MainView
    class StudyView
    class ChallengeView

    Vocab --> Level
    Challenge --> Level
    Challenge --> ChallengeMode
    Challenge --> ChallengeStatus
    ChallengeQuestion --> Vocab
    ChallengeQuestion --> AnswerResult
    WrongWord --> Vocab
    MainView --> StudyView
    MainView --> ChallengeView
    MainView --> VocabService
    MainView --> StudyService
    StudyView --> StudyService
    ChallengeView --> ChallengeService
    VocabService --> VocabDAO
    StudyService --> VocabDAO
    StudyService --> UserVocabDAO
    StudyService --> ChallengeDAO
    ChallengeService --> ChallengeDAO
    ChallengeService --> VocabDAO
    ChallengeService --> UserVocabDAO
```

## 📊 ERD（Mermaid）

```mermaid
erDiagram
    users ||--o{ user_vocab : "背誦狀態"
    vocab ||--o{ user_vocab : "被背誦"
    users ||--o{ challenges : "參加"
    challenges ||--o{ challenge_answers : "包含"
    vocab ||--o{ challenge_answers : "被考"

    users {
        int id PK
        string username UK
        string password_hash
        string role "USER / ADMIN"
        timestamp created_at
    }
    vocab {
        int id PK
        string word "日文單字"
        string reading "假名讀音"
        string meaning "英文翻譯"
        string meaning_zh "繁體中文翻譯"
        string level "N3 / N2 / N1"
    }
    user_vocab {
        int user_id PK, FK
        int vocab_id PK, FK
        boolean memorized "一般模式：是否已背"
        int correct_count "挑戰累計答對"
        int wrong_count "挑戰累計答錯"
        timestamptz updated_at
    }
    challenges {
        int id PK
        int user_id FK
        string level "N3 / N2 / N1；NULL = 混合"
        string mode "basic / advanced"
        int total "總題數"
        int correct "答對題數"
        string status "in_progress / paused / finished / abandoned"
        int elapsed_seconds "已用秒數，暫停後接著計時"
        timestamptz started_at
        timestamptz paused_at "NULL = 沒暫停過"
        timestamptz finished_at "NULL = 尚未結束"
    }
    challenge_answers {
        int id PK
        int challenge_id FK, UK "屬於哪一場挑戰"
        int question_no UK "第幾題；同一場不重複"
        int vocab_id FK, UK "同一場同一個字只出一次"
        string result "correct / wrong / skipped；NULL = 未作答"
        timestamptz answered_at "NULL = 未作答"
    }
```

---

## Demo

![demo1](./doc/images/demo1.png)