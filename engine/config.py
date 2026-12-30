"""全局配置与防守型理财约束常量。"""

import os

CAPITAL_CNY = float(os.getenv("WEALTH_CAPITAL_CNY", "1000000"))
RISK_PROFILE = "DEFENSIVE_CAPITAL_PRESERVATION"
RISK_PROFILE_LABEL = "防守保本型（目标年化 3.5%~5.5%，最大回撤 ≤ 3%，高流动性）"

# 目标约束
TARGET_RETURN_LOW = 3.5
TARGET_RETURN_HIGH = 5.5
MAX_DRAWDOWN_LIMIT = 3.0
MIN_T1_LIQUIDITY_RATIO = 35.0

# 公开只读 Supabase URL（写入必须通过环境变量 SUPABASE_SERVICE_ROLE_KEY）
DEFAULT_SUPABASE_URL = os.getenv(
    "SUPABASE_URL", "https://izfqqdjrglsqxoikoqqy.supabase.co"
).rstrip("/")

# 免费公开金融与央行 RSS 源（免 Key）
RSS_FEEDS = [
    ("美国", "央行货币政策", "Federal Reserve", "https://www.federalreserve.gov/feeds/press_monetary.xml"),
    ("欧元区", "央行货币政策", "ECB Press", "https://www.ecb.europa.eu/rss/press.html"),
    ("日本", "央行货币政策", "BOJ What's New", "https://www.boj.or.jp/en/rss/whatsnew.xml"),
    ("全球贸易", "宏观与地缘", "CNBC World", "https://www.cnbc.com/id/100727362/device/rss/rss.html"),
    ("全球金融", "金融市场", "CNBC Finance", "https://www.cnbc.com/id/10000664/device/rss/rss.html"),
    ("地缘政治", "地缘冲突", "Al Jazeera", "https://www.aljazeera.com/xml/rss/all.xml"),
]

# 基准宏观兜底快照（当网络受限或单一公开接口波动时兜底，数据经 2026-12-30 实时核验）
BASELINE_MACRO = {
    "fed_rate_upper": 4.25,
    "us_10y_yield": 5.05,
    "cn_10y_yield": 1.53,
    "cn_lpr_1y": 3.00,
    "cn_lpr_5y": 3.50,
    "ecb_deposit_rate": 2.75,
    "boj_policy_rate": 1.50,
    "usdcny_rate": 7.2850,
    "gold_usd_oz": 3540.00,
    "dxy_index": 107.80,
    "vix_index": 17.60,
}

# 关键词风险词典：用于定量提取地缘政治与金融政策冲击分
RISK_KEYWORDS = {
    "HIGH": [
        ("tariff", "关税与贸易", "INFLATIONARY", 9.0),
        ("sanction", "地缘冲突", "RISK_OFF", 9.5),
        ("hormuz", "地缘冲突", "INFLATIONARY", 12.0),
        ("middle east", "地缘冲突", "RISK_OFF", 8.5),
        ("war", "地缘冲突", "RISK_OFF", 10.0),
        ("rate hike", "央行货币政策", "RISK_OFF", 8.0),
        ("raises interest", "央行货币政策", "RISK_OFF", 8.0),
        ("inflation", "财政与债务", "INFLATIONARY", 6.5),
        ("debt ceiling", "财政与债务", "RISK_OFF", 9.0),
        ("default", "财政与债务", "RISK_OFF", 11.0),
        ("taiwan", "地缘冲突", "RISK_OFF", 10.0),
        ("oil surge", "能源与大宗", "INFLATIONARY", 8.5),
    ],
    "MEDIUM": [
        ("federal reserve", "央行货币政策", "MIXED", 5.5),
        ("fomc", "央行货币政策", "MIXED", 6.0),
        ("ecb", "央行货币政策", "MIXED", 5.0),
        ("bank of japan", "央行货币政策", "MIXED", 5.5),
        ("china", "财政与债务", "MIXED", 4.5),
        ("treasury", "财政与债务", "MIXED", 5.0),
        ("trade", "关税与贸易", "MIXED", 4.5),
        ("gold", "能源与大宗", "RISK_OFF", 4.0),
        ("stimulus", "财政与债务", "RISK_ON", 4.0),
        ("rate cut", "央行货币政策", "RISK_ON", 5.0),
    ],
}
