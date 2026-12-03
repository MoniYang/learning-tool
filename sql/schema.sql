-- =============================================
-- 期末專題模板 — 資料庫初始化腳本
-- =============================================
-- 使用方式：
--   psql -U postgres -h localhost -d myproject -f sql/schema.sql
-- =============================================

-- 1. 使用者表
CREATE TABLE IF NOT EXISTS users (
    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(30) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20) NOT NULL DEFAULT 'USER', -- USER / ADMIN
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS vocab (
   id         SERIAL PRIMARY KEY,   -- 單字編號，自動 1, 2, 3…，其他 table 用它來指向單字
   word       TEXT NOT NULL,        -- 日文單字，例如「作法」
   reading    TEXT,                 -- 假名讀音，例如「さほう」；純假名的字可能是空的
   meaning    TEXT NOT NULL,        -- 英文翻譯（原始資料來源）
   meaning_zh TEXT,                 -- 繁體中文翻譯；沒有翻譯時程式會改顯示英文
   level      TEXT NOT NULL CHECK (level IN ('N5','N4','N3','N2','N1')),  -- JLPT 等級
   UNIQUE (word, reading, level)    -- 同等級裡「單字＋讀音」不重複；CSV 同步時用它判斷是哪個字
);
-- ⚠️ vocab 的資料不寫在這裡：程式啟動時會自動從 data/vocab/n1.csv ~ n5.csv 同步


-- 2. 每個會員對每個單字的背誦狀態（一般模式 + 挑戰累計）
CREATE TABLE IF NOT EXISTS user_vocab (
    user_id       INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,  -- 哪個會員；會員刪除時這些紀錄一起刪
    vocab_id      INTEGER NOT NULL REFERENCES vocab(id) ON DELETE CASCADE,  -- 哪個單字；單字刪除時紀錄一起刪
    memorized     BOOLEAN NOT NULL DEFAULT false,     -- 一般模式：是否已背起來
    correct_count INTEGER NOT NULL DEFAULT 0,         -- 挑戰模式：這個字累計答對幾次
    wrong_count   INTEGER NOT NULL DEFAULT 0,         -- 挑戰模式：這個字累計答錯幾次（錯題本用）
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(), -- 最後一次變動的時間（UPDATE 時要自己設 now()）
    PRIMARY KEY (user_id, vocab_id)                   -- 一個會員對一個單字只會有一筆
);

-- 3. 每一場挑戰
CREATE TABLE IF NOT EXISTS challenges (
    id          SERIAL PRIMARY KEY,                   -- 挑戰編號，自動產生
    user_id     INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,  -- 誰的挑戰
    level       TEXT CHECK(level IN('N5','N4','N3','N2','N1')),                       -- 挑戰範圍：'N5'〜'N1'；NULL = 全部等級混合
    total       INTEGER NOT NULL CHECK (total > 0),               -- 這場共幾題
    correct     INTEGER NOT NULL DEFAULT 0 CHECK (correct >= 0),  -- 這場答對幾題
    mode        TEXT NOT NULL DEFAULT 'basic' CHECK (mode IN ('basic','advanced')),  -- 題型：basic = 秀單字選意思；advanced = 只秀讀音選意思
    status TEXT NOT NULL DEFAULT 'in_progress' CHECK(status IN('in_progress','paused','finished','abandoned')),  -- 作答中 / 中途離席 / 完成 / 放棄
    started_at  TIMESTAMPTZ NOT NULL DEFAULT now(),   -- 開始時間，自動填入
    paused_at   TIMESTAMPTZ,                          -- 最後一次暫停的時間；NULL = 沒暫停過
    elapsed_seconds INTEGER NOT NULL DEFAULT 0 CHECK(elapsed_seconds >=0 ),  -- 已用秒數；暫停時存下，回來接著計時
    finished_at TIMESTAMPTZ                           -- 完成或放棄的時間；NULL = 尚未結束
);

-- 4. 挑戰裡每一題的作答
CREATE TABLE IF NOT EXISTS challenge_answers (
   id           SERIAL PRIMARY KEY,                  -- 作答紀錄編號，自動產生
   question_no  INTEGER NOT NULL CHECK ( question_no > 0 ),  -- 第幾題，續做時照這個順序
   challenge_id INTEGER NOT NULL REFERENCES challenges(id) ON DELETE CASCADE,  -- 屬於哪一場挑戰；挑戰刪除時一起刪
   vocab_id     INTEGER NOT NULL REFERENCES vocab(id) ON DELETE CASCADE,       -- 這題考哪個單字；單字刪除時一起刪
   result       TEXT CHECK (result IN ('correct', 'wrong', 'skipped')),  -- 作答結果：答對 / 答錯 / 跳過；NULL = 還沒作答
   answered_at  TIMESTAMPTZ ,  -- 作答時間；NULL = 還沒作答（查「近 7 天錯題」用）
   UNIQUE (challenge_id,question_no),
   UNIQUE (challenge_id,vocab_id)
);

-- 常用查詢的索引
CREATE INDEX IF NOT EXISTS idx_vocab_level             ON vocab(level);                         -- 依等級查單字
CREATE INDEX IF NOT EXISTS idx_challenges_user         ON challenges(user_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_challenges_status       ON challenges(user_id, status);          -- 查「有沒有未完成挑戰」
CREATE INDEX IF NOT EXISTS idx_challenge_answers_vocab ON challenge_answers(vocab_id);
CREATE INDEX IF NOT EXISTS idx_user_vocab_memorized    ON user_vocab(user_id, memorized);

-- =============================================
-- 種子資料：測試帳號
-- 密碼 hash = Integer.toHexString(password.hashCode())
--   admin / Aa1234 → 7458f082
--   demo  / Aa1234 → 7458f082
-- 單字資料不用另外匯入：執行程式時會自動從 data/vocab/*.csv 同步
-- =============================================
INSERT INTO users (username, password_hash, role)
VALUES ('admin', '7458f082', 'ADMIN'),
       ('demo',  '7458f082', 'USER')
ON CONFLICT (username) DO NOTHING;
