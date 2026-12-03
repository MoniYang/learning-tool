# 🇯🇵 日文單字學習系統

> JLPT N5〜N1 單字學習 CLI 程式（Java + JDBC + PostgreSQL）
> 收錄 **8036 個單字**，提供瀏覽、搜尋、背單字、選擇題挑戰（可暫停續做）、錯題本與學習統計。
> 單字資料用 CSV 管理，程式啟動時自動同步到資料庫。

## 📑 目錄

- [功能](#-功能)
- [快速開始](#-快速開始)
- [操作說明](#-操作說明)
- [更新單字資料（CSV）](#-更新單字資料csv)
- [專案架構](#️-專案架構)
- [架構說明](#-架構說明)
- [業務規則](#-業務規則)
- [類別圖](#-類別圖mermaid)
- [ERD](#-erdmermaid)
- [從舊版資料庫升級](#-從舊版資料庫升級)
- [常見問題](#-常見問題)
- [資料說明](#-資料說明)
- [Demo](#-demo)

## ✨ 功能

| 選單 | 功能 | 用到的資料表 |
|------|------|------|
| 📖 瀏覽單字 | 依等級分頁瀏覽，一頁 20 個 | vocab |
| 🔍 搜尋單字 | 用日文、讀音、中文或英文搜尋 | vocab |
| ✏️ 背單字 | 字卡模式：看日文 → 看答案 → 標記「背起來了」，只出還沒背的字 | vocab、user_vocab |
| 📝 挑戰模式 | 四選一選擇題、計時，可暫停離開、下次登入從同一題接著計時 | challenges、challenge_answers、user_vocab |
| 📕 錯題本 | 最常答錯的字、近 7 天答錯的字、用錯題再挑戰一次 | user_vocab、challenge_answers |
| 📊 學習統計 | 各等級背誦進度、挑戰場數與平均正確率 | 全部 |

**挑戰模式有兩種題型：**

| 題型 | 題目顯示 | 說明 |
|------|------|------|
| 基本 | `作法（さほう）` | 看單字＋讀音選中文意思 |
| 進階 | `さほう` | **只看讀音**選中文意思。不給漢字，沒辦法靠中文猜；答完才公布漢字 |

## 🚀 快速開始

### 需要的環境

| 項目 | 版本 |
|------|------|
| JDK | **17 以上**（程式用到 record、text block 等語法） |
| PostgreSQL | 16（用 Docker 跑最簡單） |
| PostgreSQL JDBC Driver | `lib/postgresql-*.jar`（`run.sh` 會自動下載） |

### 1. 建立資料庫

```bash
# 啟動 PostgreSQL（帳號、密碼、port 要和 DatabaseConfig.java 一致）
docker run -d --name learning_tool -p 5431:5432 \
  -e POSTGRES_PASSWORD=learning_tool \
  postgres:16

# 建立資料表 + 測試帳號（電腦沒裝 psql 的話，用 docker exec 借容器裡的）
docker exec -i learning_tool psql -U postgres -d postgres < sql/schema.sql
```

> 單字**不用另外匯入**：第一次執行程式時，會自動從 `data/vocab/*.csv` 寫進資料庫。

連線設定在 [`DatabaseConfig.java`](src/main/java/com/template/config/DatabaseConfig.java)：

| 設定 | 值 |
|------|------|
| URL | `jdbc:postgresql://localhost:5431/postgres` |
| 帳號 | `postgres` |
| 密碼 | `learning_tool` |

### 2. 編譯 & 執行

**Mac / Linux**

```bash
chmod +x run.sh
./run.sh
```

**Windows**：先手動下載 [postgresql-42.7.3.jar](https://jdbc.postgresql.org/download/postgresql-42.7.3.jar) 放到 `lib\`，再執行 `run.bat`。

**IntelliJ IDEA**：直接執行 `Main.java`，第一次要先設定好專案（見[常見問題](#-常見問題)）。

> ⚠️ 一定要在**專案根目錄**執行，程式才找得到 `data/vocab/`。

啟動時會看到：

```
正在連線資料庫... ✅ 成功！
正在同步單字資料... ✅ 已是最新（共 8036 個單字）
```

### 3. 測試帳號

| 帳號 | 密碼 | 角色 |
|------|------|------|
| admin | Aa1234 | 管理者 |
| demo | Aa1234 | 一般使用者 |

也可以在登入畫面選「註冊」建立新帳號。

## 🎮 操作說明

### 主選單

```
[1] 📖 瀏覽單字    [2] 🔍 搜尋單字    [3] ✏️ 背單字
[4] 📝 挑戰模式    [5] 📕 錯題本      [6] 📊 學習統計
[0] 🚪 登出（回到登入畫面）
```

### 各畫面的按鍵

| 畫面 | 按鍵 |
|------|------|
| 瀏覽單字 | `n`／Enter 下一頁、`p` 上一頁、輸入數字跳頁、`q` 返回 |
| 背單字 | Enter 看答案 → `y` 背起來了、`n` 還沒（這輪不再出現）、`q` 結束 |
| 挑戰作答 | `1`〜`4` 選答案、`s` 跳過、`p` 暫停離開、`q` 放棄 |
| 選擇題數 | 5〜50，直接按 Enter = 10 題 |
| 選擇題型 | `1` 基本、`2` 進階，直接按 Enter = 基本 |

### 暫停與繼續

- 作答到一半按 `p`，會存下目前題號和已用時間
- 下次登入時會提醒「你有一場未完成的挑戰」，選擇繼續就從同一題、同樣的計時接著考
- 也可以從「挑戰模式 → 繼續未完成的挑戰」進入

## 📚 更新單字資料（CSV）

單字放在 `data/vocab/`，一個等級一個檔案：

| 檔案 | 等級 | 單字數 |
|------|------|------|
| `n5.csv` | N5 入門 | 718 |
| `n4.csv` | N4 初級 | 668 |
| `n3.csv` | N3 中級 | 2140 |
| `n2.csv` | N2 中高級 | 1811 |
| `n1.csv` | N1 高級 | 2699 |

**改完 CSV 後重新執行程式，資料庫就會自動跟著更新**，不用手動下 SQL。

### CSV 格式

```csv
word,reading,meaning,meaning_zh
作法,さほう,"manners, etiquette, propriety",禮儀、禮節、做法
ああ,ああ,"Ah!, Oh!",啊、哦（感嘆）
```

| 欄位 | 說明 |
|------|------|
| `word` | 日文單字（必填） |
| `reading` | 假名讀音；空白 = 跟 `word` 一樣（純假名的字） |
| `meaning` | 英文意思（必填） |
| `meaning_zh` | 繁體中文意思；空白時程式會改顯示英文 |

內容有逗號時要用雙引號包起來，例如 `"manners, etiquette"`。

### 同步規則

等級由**檔名**決定（`n3.csv` 裡的字就是 N3），用「單字＋讀音」判斷是不是同一個字：

| CSV 的變動 | 資料庫會 |
|------|------|
| 新增一列 | 新增這個字 |
| 改了 `meaning` / `meaning_zh` | 更新內容（單字 id 不變，背誦與錯題紀錄保留） |
| 刪掉一列 | 刪除這個字 ⚠️ **這個字的背誦、挑戰紀錄會一起刪掉** |
| 改了 `word` 或 `reading` | 視為「刪掉舊的、新增一個新的」（紀錄一樣會被刪掉） |

有變動時，啟動畫面會列出每個等級的結果：

```
正在同步單字資料...
  ✅ N5：新增 1、更新 1、刪除 1（共 718 個）
```

🛡️ **安全機制**：某個等級的 CSV **不存在、是空的、或有格式錯誤**（例如 `meaning` 空白）時，那個等級整個跳過不動，避免不小心把資料庫的字刪光。啟動時會顯示原因和出錯的列數：

```
  ⚠️  N4：CSV 有 1 個錯誤，這個等級先不同步：第 6 列 meaning 是空的（大抵）
```

> 💡 用 Excel 編輯時，請存成「**CSV UTF-8（逗號分隔）**」，不然日文會變亂碼。

## 🏗️ 專案架構

```
learning-tool/
├── src/main/java/com/template/
│   ├── Main.java                      ← 程式入口（連線 → 同步單字 → 主畫面）
│   ├── config/
│   │   └── DatabaseConfig.java        ← JDBC 連線設定
│   ├── model/
│   │   ├── enums/
│   │   │   ├── Level.java             ← JLPT 等級 N5 〜 N1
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
│   │   ├── VocabDAO.java              ← vocab（查詢、出題、CSV 同步）
│   │   ├── UserVocabDAO.java          ← user_vocab（背誦狀態、錯題）
│   │   └── ChallengeDAO.java          ← challenges + challenge_answers（交易）
│   ├── service/
│   │   ├── VocabService.java          ← 瀏覽分頁、搜尋
│   │   ├── StudyService.java          ← 背單字、錯題本、統計
│   │   ├── ChallengeService.java      ← 出題、作答、暫停 / 繼續 / 放棄
│   │   └── VocabImportService.java    ← 啟動時把 data/vocab/*.csv 同步進資料庫
│   ├── util/
│   │   └── CsvParser.java             ← 讀 CSV（支援引號、逗號、換行、BOM）
│   └── view/
│       ├── BaseView.java              ← 共用輸入工具（選等級、確認、進度條）
│       ├── MainView.java              ← 登入、主選單、瀏覽、搜尋、統計
│       ├── StudyView.java             ← 背單字、錯題本
│       └── ChallengeView.java         ← 挑戰模式
├── data/vocab/
│   └── n5.csv ~ n1.csv                ← 單字資料（每個等級一個檔，改這裡就好）
├── sql/
│   └── schema.sql                     ← 建表 + 測試帳號
├── run.sh                             ← Mac/Linux 一鍵執行
└── run.bat                            ← Windows 一鍵執行
```

## 📐 架構說明

```
View（畫面）  →  Service（邏輯）  →  DAO（資料庫）  →  PostgreSQL
  ↑ Scanner         ↑ 驗證/判斷         ↑ SQL/JDBC
  ↓ println         ↓ 回傳結果         ↓ 回傳 Model
```

### 各層職責

| 層 | 職責 | 可以做 | 不能做 |
|----|------|--------|--------|
| **View** | 使用者互動 | Scanner / println / 選單 | 寫 SQL、直接呼叫 DAO |
| **Service** | 業務邏輯 | 驗證 / 計算 / 呼叫 DAO | 碰 Scanner |
| **DAO** | 資料存取 | SQL / JDBC / 回傳 Model | 業務判斷 |
| **Model** | 資料結構 | 屬性 / Getter / 業務方法 | 碰資料庫 |

### 交易（Transaction）

會同時改好幾張表的動作，用交易確保「全部成功才生效，中途失敗就全部取消」：

| 動作 | 一起寫入的表 |
|------|------|
| 建立挑戰 | `challenges` + 每一題的 `challenge_answers` |
| 作答一題 | `challenge_answers`（結果）+ `challenges`（分數、秒數）+ `user_vocab`（累計答對 / 答錯） |
| 同步單字 CSV | 同一個等級的新增、更新、刪除 |

## 📏 業務規則

- 一場挑戰 **5〜50 題**
- 同一時間只能有**一場未完成**的挑戰，要先繼續或放棄，才能開新的
- 每題 4 個選項：1 個正確答案 + 3 個**同等級**的錯誤選項
- 錯誤選項會**排除同音字**的意思。例如題目是 `まく`，選項不會同時出現「幕」和「巻く」的意思（全部 1039 個同音字都驗證過）
- **跳過算答錯**，會累計到錯題本
- 同一題不會重複計分（已作答的題目不能再送出）
- 「背起來了」只記在一般模式；挑戰模式只累計答對 / 答錯次數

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
        -String meaning
        -String meaningZh
        -Level level
        +getDisplayMeaning() String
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
        N5
        N4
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
    class UserDAO {
        +login() User
        +register() int
    }
    class VocabDAO {
        +findByLevel() List~Vocab~
        +findRandom() List~Vocab~
        +search() List~Vocab~
        +findNotMemorized() List~Vocab~
        +findDistractors() List~String~
        +syncLevel() int[]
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
    class VocabService {
        +getPage() List~Vocab~
        +search() List~Vocab~
    }
    class StudyService {
        +getNextBatch() List~Vocab~
        +getMostWrong() List~WrongWord~
        +getMemorizedCounts() Map
    }
    class ChallengeService {
        +startRandom() Challenge
        +startFromWrongWords() Challenge
        +buildChoices() Choices
        +submitAnswer() boolean
    }
    class VocabImportService {
        +syncAll() List~LevelResult~
    }
    class CsvParser {
        +read() List~Map~
    }
    class BaseView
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
    BaseView <|-- MainView
    BaseView <|-- StudyView
    BaseView <|-- ChallengeView
    MainView --> StudyView
    MainView --> ChallengeView
    MainView --> UserDAO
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
    VocabImportService --> CsvParser
    VocabImportService --> VocabDAO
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
        string word UK "日文單字"
        string reading UK "假名讀音"
        string meaning "英文翻譯"
        string meaning_zh "繁體中文翻譯"
        string level UK "N5 〜 N1；(word, reading, level) 不重複"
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
        string level "N5 〜 N1；NULL = 全部混合"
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

刪除使用者或單字時，相關的 `user_vocab`、`challenges`、`challenge_answers` 會一起刪除（`ON DELETE CASCADE`）。

## 🔄 從舊版資料庫升級

`schema.sql` 用的是 `CREATE TABLE IF NOT EXISTS`，**已經存在的表不會被修改**。如果你的資料庫是用舊版 `schema.sql` 建的（只有 N3〜N1、沒有題型），請執行一次下面的 SQL：

```sql
-- 挑戰題型（基本 / 進階）
ALTER TABLE challenges ADD COLUMN IF NOT EXISTS mode TEXT NOT NULL DEFAULT 'basic'
    CHECK (mode IN ('basic', 'advanced'));

-- 開放 N5、N4
ALTER TABLE challenges DROP CONSTRAINT IF EXISTS challenges_level_check;
ALTER TABLE challenges ADD CONSTRAINT challenges_level_check CHECK (level IN ('N5','N4','N3','N2','N1'));
ALTER TABLE vocab ADD CONSTRAINT vocab_level_check CHECK (level IN ('N5','N4','N3','N2','N1'));

-- CSV 同步用：同等級裡「單字＋讀音」不重複
ALTER TABLE vocab ADD CONSTRAINT vocab_word_reading_level_key UNIQUE (word, reading, level);
```

執行完再啟動程式，N5、N4 的單字就會自動同步進來。

## ❓ 常見問題

**Q：啟動時顯示「找不到 data/vocab」**
程式要在**專案根目錄**執行。IntelliJ 的話，到 Run → Edit Configurations，把 Working directory 設成專案資料夾。

**Q：IntelliJ 裡 `Main.java` 旁邊沒有綠色 ▶ 執行按鈕**
專案還沒被認成 Java 專案：
1. 在 `src/main/java` 上按右鍵 → **Mark Directory as → Sources Root**
2. **File → Project Structure → Modules → Dependencies**，按 `+` 加入 `lib/postgresql-*.jar`

**Q：出現「The output path is not specified」**
**File → Project Structure → Project**，把 **Compiler output** 設成專案底下的 `out` 資料夾。

**Q：出現「Cannot compile module … configured for JVM target 26」**
Language level 比你安裝的 JDK 新。到 **Project Structure → Project** 把 **Language level** 改成 `SDK default`，**Modules → Sources** 的 Language level 改成 `Project default`。

**Q：出現「找不到 PostgreSQL JDBC Driver」**
`lib/` 裡沒有 jar 檔。Mac 執行 `./run.sh` 會自動下載；Windows 請手動下載後放進 `lib\`。

**Q：連線資料庫失敗**
確認 Docker 容器有在跑（`docker ps` 看得到 `learning_tool`），以及 `DatabaseConfig.java` 的 port、密碼跟 `docker run` 時設定的一樣。

**Q：帳號密碼明明是對的卻登不進去**
資料庫的 `password_hash` 要存「算過的值」，不能存明文。程式會把輸入的密碼用 `Integer.toHexString(password.hashCode())` 算過再比對，例如 `Aa1234` → `7458f082`。（這是教學用的簡易寫法，正式專案請用 BCrypt。）

## 📝 資料說明

- N1〜N3 的英文意思與繁體中文翻譯來自原始單字資料
- **N4、N5 的繁體中文翻譯由 AI 產生**，可能有不夠精確的地方，發現錯誤可以直接改 CSV
- 原始資料中已知有幾個寫法或讀音可疑的字，還沒修正：

| 等級 | 字 | 問題 |
|------|------|------|
| N4 | `下る` | 讀音標成 `さがる`，一般讀 `くだる` |
| N4 | `落る`、`楽む` | 一般寫作 `落ちる`、`楽しむ` |
| N4 | `いただく` | `reading` 欄寫的是漢字 `頂く` |
| N4 | `運動`、`心配` 等 26 個 | `reading` 多了 `する`（例如 `うんどうする`） |
| N5 | `ラジオカセ` | 一般寫作 `ラジカセ` |
| N1〜N4 | 51 個字 | `word` 欄夾了括號註記，例如 `すみません (かん)` |

## 🎬 Demo

**背單字（字卡模式）**

```
┌──────────────────────────────
│ [N3]  作法
└──────────────────────────────
（按 Enter 看答案，q 結束）
  讀音：さほう
  意思：禮儀、禮節、做法
[y] 背起來了  [n] 還沒  [q] 結束 > y
  ✅ 已標記
```

**挑戰模式（進階題型）**

```
── 第 3 / 5 題　⏱ 00:42　✅ 1 ──
   りこう   的意思是？
   [1] 然而、可是
   [2] 聰明、伶俐
   [3] 剩餘、殘留
   [4] 活躍、大顯身手
   [s] 跳過  [p] 暫停離開  [q] 放棄
> 2
✅ 答對了！利口（りこう）＝聰明、伶俐
```

**暫停後重新登入**

```
✅ 歡迎回來，admin！

⏸️  你有一場未完成的挑戰：N3・進階，第 3 / 5 題，已用 00:42
要現在繼續嗎？ (y/n): y

▶️  繼續挑戰：從第 3 題開始，已用 00:42
```

**挑戰結果**

```
╔══════════ 🏁 挑戰完成 ══════════╗
  範圍：N3（進階）
  得分：4 / 5（80%）
  用時：01:35
╚═════════════════════════════════╝
要複習的字（已加入錯題本）：
  ❌ 答錯  [N3] センター  中心
```

**學習統計**

```
═══════════ 📊 學習統計 ═══════════
【背單字進度】
  N5  █████░░░░░ 50%   356 / 718
  N4  ██░░░░░░░░ 18%   120 / 668
  N3  ░░░░░░░░░░ 4%     85 / 2140
  N2  ░░░░░░░░░░ 0%      0 / 1811
  N1  ░░░░░░░░░░ 0%      0 / 2699
  合計 █░░░░░░░░░ 7%    561 / 8036

【挑戰成績】（只算已完成的挑戰）
  完成 1 場，共 5 題，答對 4 題
  平均正確率 ████████░░ 80%
```
