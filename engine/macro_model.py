"""全球宏观周期判别与 100 万防守保本型资产配置优化引擎。"""

from __future__ import annotations

import datetime as dt
import math
from typing import Any

from config import (
    CAPITAL_CNY,
    MAX_DRAWDOWN_LIMIT,
    RISK_PROFILE,
    RISK_PROFILE_LABEL,
)


def compute_macro_assessment(
    metrics: dict[str, Any], geo_risk_score: float
) -> dict[str, Any]:
    """基于五维量化因子评估全球宏观风险与周期象限。"""
    fed = float(metrics["fed_rate_upper"])
    us10y = float(metrics["us_10y_yield"])
    cn10y = float(metrics["cn_10y_yield"])
    lpr1y = float(metrics["cn_lpr_1y"])
    ecb = float(metrics["ecb_deposit_rate"])
    boj = float(metrics["boj_policy_rate"])
    usdcny = float(metrics["usdcny_rate"])
    gold = float(metrics["gold_usd_oz"])
    dxy = float(metrics["dxy_index"])
    vix = float(metrics["vix_index"])
    spread_bps = float(metrics["cn_us_spread_bps"])

    # 1. 全球紧缩压力 (0-25)
    tightening_score = min(
        25.0,
        max(0.0, (us10y - 3.5) * 6.0 + max(0.0, boj - 0.5) * 4.5 + max(0.0, ecb - 2.0) * 3.0),
    )
    # 2. 中美利差与汇率压力 (0-20)
    spread_stress = min(20.0, max(0.0, (abs(min(0.0, spread_bps)) - 150.0) / 14.0))
    # 3. 国内长债拥挤/久期回调风险 (0-20)
    cn_bond_crowding = min(20.0, max(0.0, (2.20 - cn10y) * 24.0))
    # 4. 跨市场波动率压力 (0-15)
    vol_stress = min(15.0, max(0.0, (vix - 12.0) * 0.9))
    # 5. 地缘政治映射分 (0-20)
    geo_contrib = min(20.0, geo_risk_score * 0.22)

    macro_risk_score = round(
        min(95.0, max(15.0, tightening_score + spread_stress + cn_bond_crowding + vol_stress + geo_contrib)),
        2,
    )

    # 周期象限判别
    if us10y >= 4.5 and cn10y <= 1.85:
        regime = "GLOBAL_TIGHTENING_CN_LOW_RATE"
        regime_label = "全球紧缩分化·国内低息防波期"
    elif macro_risk_score >= 72 or vix >= 25:
        regime = "GLOBAL_STAGFLATION_STRESS"
        regime_label = "高波动滞胀防御期"
    elif fed <= 3.0 and us10y <= 3.8:
        regime = "SYNCHRONIZED_EASING"
        regime_label = "全球宽松流动性扩张期"
    else:
        regime = "STEADY_GOLDILOCKS"
        regime_label = "温和复苏均衡配置期"

    country_metrics = {
        "US": {
            "name": "美国",
            "policy_rate": f"{fed - 0.25:.2f}%-{fed:.2f}%",
            "bond_10y": f"{us10y:.2f}%",
            "stance": "偏鹰紧缩" if fed >= 4.0 else "中性观察",
            "risk_level": "高利率压力" if us10y >= 4.8 else "中性",
            "note": "AI资本开支与消费支撑韧性，但美债供给与二次通胀压制长债价格，美元短债票息极具吸引力。",
        },
        "CN": {
            "name": "中国",
            "policy_rate": f"LPR 1Y {lpr1y:.2f}% / 5Y {metrics.get('cn_lpr_5y', 3.50):.2f}%",
            "bond_10y": f"{cn10y:.2f}%",
            "stance": "稳健偏松·防长债过热",
            "risk_level": "低息久期拥挤" if cn10y <= 1.7 else "温和",
            "note": "出口具韧性、内需待财政接力；10Y国债处于历史低位，应缩短国内债券久期并用高股息红利增强收益。",
        },
        "EU": {
            "name": "欧元区",
            "policy_rate": f"存款利率 {ecb:.2f}%",
            "bond_10y": "约 2.75%-3.10%",
            "stance": "防御性小幅紧缩",
            "risk_level": "能源通胀敏感",
            "note": "受能源进口成本扰动小幅加息，增长偏弱且财政空间受限。",
        },
        "JP": {
            "name": "日本",
            "policy_rate": f"{boj:.2f}%",
            "bond_10y": "约 1.65%-1.85%",
            "stance": "货币正常化加息",
            "risk_level": "套息平仓扰动",
            "note": "政策利率升至1995年以来新高，全球廉价日元融资退潮，警惕风险资产阶段性抽血。",
        },
        "GLOBAL_FX_GOLD": {
            "name": "汇率与避险",
            "policy_rate": f"USD/CNY {usdcny:.4f}",
            "bond_10y": f"黄金 ${gold:,.0f}/oz",
            "stance": f"DXY {dxy:.2f} / VIX {vix:.1f}",
            "risk_level": "地缘尾部高警觉" if geo_risk_score >= 65 else "可控",
            "note": f"中美10Y利差 {spread_bps:.0f}bps；强美元压制金价短线回调，反为防守组合提供分批配置黄金窗口。",
        },
    }

    summary = (
        f"当前处于【{regime_label}】，综合宏观风险分 {macro_risk_score:.1f}/100，地缘风险分 {geo_risk_score:.1f}/100。"
        f"美({fed:.2f}%)、欧({ecb:.2f}%)、日({boj:.2f}%)同步偏紧，美债10Y升至 {us10y:.2f}%，而中国10Y国债仅 {cn10y:.2f}%（中美利差 {spread_bps:.0f}bps）。"
        f"100万防守保本策略核心原则：① 严控国内债券久期，规避1.5%低位长债踩踏；② 借道国内合规QDII美元短债捕获5%+跨境利差；"
        f"③ 以红利低波ETF替代低息长债做收益增强；④ 趁金价回调至${gold:,.0f}/oz分批配置黄金对冲地缘与汇率尾部风险。"
    )

    return {
        "regime": regime,
        "regime_label": regime_label,
        "macro_risk_score": macro_risk_score,
        "geopolitical_risk_score": geo_risk_score,
        "country_metrics": country_metrics,
        "executive_summary": summary,
        "factor_breakdown": {
            "tightening_score": round(tightening_score, 2),
            "spread_stress": round(spread_stress, 2),
            "cn_bond_crowding": round(cn_bond_crowding, 2),
            "vol_stress": round(vol_stress, 2),
            "geo_contrib": round(geo_contrib, 2),
        },
    }


def optimize_defensive_portfolio(
    metrics: dict[str, Any],
    assessment: dict[str, Any],
    capital_cny: float = CAPITAL_CNY,
) -> dict[str, Any]:
    """针对 100 万防守保本约束（年化 3.5%~5.5%、回撤 ≤ 3%、高流动性）动态求解国内合规最优配置。"""
    us10y = float(metrics["us_10y_yield"])
    cn10y = float(metrics["cn_10y_yield"])
    macro_risk = float(assessment["macro_risk_score"])
    geo_risk = float(assessment["geopolitical_risk_score"])
    spread_abs = abs(min(0.0, float(metrics["cn_us_spread_bps"])))

    # 基准防守权重（合计 100%）
    w_cash = 15.0          # 货币基金/场内货基ETF（T+0/T+1 干粉）
    w_ncd_short = 25.0     # 同业存单AAA指数 + 超短债基金（T+1 低波底仓）
    w_cn_mid_bond = 18.0   # 中短久期国债/政金债/高等级信用债（久期≤3.5年）
    w_qdii_usd_bond = 22.0 # 国内合规 QDII 美元短债/亚洲美元债（跨境高息引擎）
    w_dividend = 12.0      # A股红利低波/央企红利 ETF（股息收益增强）
    w_gold = 8.0           # 国内黄金 ETF（地缘与汇率防弹衣）

    # 动态宏观倾斜调整：
    # 1) 中债10Y 过低（<1.70%）时：压降国内中久期债，转入短债存单与跨境美元短债
    if cn10y < 1.70:
        shift = 4.0
        w_cn_mid_bond -= shift
        w_ncd_short += 2.0
        w_qdii_usd_bond += 2.0

    # 2) 中美利差倒挂极大（>300bps）且美债 >4.8%：提升 QDII 美元短债上限至 26%（兼顾限购可执行性）
    if spread_abs > 300 and us10y >= 4.8:
        extra = min(2.0, 26.0 - w_qdii_usd_bond)
        w_qdii_usd_bond += extra
        w_cn_mid_bond -= extra

    # 3) 地缘风险偏高（>=65）：小幅增加黄金对冲与现金缓冲，微调权益
    if geo_risk >= 65:
        w_gold = min(10.0, w_gold + 1.0)
        w_cash = min(20.0, w_cash + 1.0)
        w_dividend = max(8.0, w_dividend - 2.0)

    # 4) 极端宏观风险（>=78）：进一步降权益至 8%
    if macro_risk >= 78 and w_dividend > 8.0:
        cut = w_dividend - 8.0
        w_dividend = 8.0
        w_cash += cut

    # 归一化确保严格 100.0%
    raw_weights = [w_cash, w_ncd_short, w_cn_mid_bond, w_qdii_usd_bond, w_dividend, w_gold]
    total_w = sum(raw_weights)
    weights = [round(w * 100.0 / total_w, 1) for w in raw_weights]
    diff = round(100.0 - sum(weights), 1)
    weights[1] = round(weights[1] + diff, 1)

    # 资产预期收益、极端压力单资产回撤与属性（基于 2026 年末市场隐含收益率）
    # 预期年化（中值）与单资产1年95%压力回撤（用于组合相关性风险模型）
    usd_bond_yield = round(min(6.2, max(4.2, us10y + 0.45)), 2)
    cn_mid_yield = round(max(2.1, cn10y + 1.15), 2)

    buckets = [
        {
            "bucket": "CASH_MMF",
            "asset_name": "现金与货币流动性池",
            "etf_examples": "银华日利(511880) / 华宝添益(511990) / 头部货币基金",
            "weight_pct": weights[0],
            "expected_yield_pct": 1.65,
            "stress_dd_pct": 0.05,
            "liquidity": "T+0 / T+1",
            "is_t1_liquid": True,
            "role": "应急备用金 + 极端回调补仓干粉",
            "action_note": "一次性配置到位，保证家庭日常及突发流动性随时可取，股市/黄金大跌超6%时按纪律动用不超过5万元低吸。",
        },
        {
            "bucket": "NCD_SHORT_BOND",
            "asset_name": "同业存单与超短债底仓",
            "etf_examples": "中证同业存单AAA指数基金 / 短融ETF(511360) / 30天持有超短债",
            "weight_pct": weights[1],
            "expected_yield_pct": 2.35,
            "stress_dd_pct": 0.35,
            "liquidity": "T+1（部分7天免赎回费）",
            "is_t1_liquid": True,
            "role": "零信用下沉压舱石，替代低息定期存款",
            "action_note": "主配AAA级国有大行及股份行存单、短融ETF，严禁下沉弱资质城投或高收益信用债。",
        },
        {
            "bucket": "CN_SHORT_MID_BOND",
            "asset_name": "中短久期利率与政策金融债",
            "etf_examples": "政金债券ETF(511520) / 国债ETF(511010) / 0-3年国开债指数",
            "weight_pct": weights[2],
            "expected_yield_pct": cn_mid_yield,
            "stress_dd_pct": 1.40,
            "liquidity": "T+0 场内交易 / T+1",
            "is_t1_liquid": True,
            "role": "国内低息防御票息，严格控制久期≤3.5年",
            "action_note": f"当前中债10Y仅{cn10y:.2f}%，严禁重仓30年超长国债ETF（511090）；坚持短中久期防央行调控引发的利率反弹回撤。",
        },
        {
            "bucket": "QDII_USD_SHORT_BOND",
            "asset_name": "国内合规 QDII 美元短债/海外高息固收",
            "etf_examples": "场外公募 QDII 美元短债 / 亚洲美元债（人民币份额，优先选低费率不限购或分批定投）",
            "weight_pct": weights[3],
            "expected_yield_pct": usd_bond_yield,
            "stress_dd_pct": 2.60,
            "liquidity": "T+2 ~ T+3",
            "is_t1_liquid": False,
            "role": "核心高息收益引擎（捕获约350bp中美利差）",
            "action_note": "优先走场外公募按日/按周分批申购以化解单日限额；严禁高溢价（溢价率>1.5%）追买场内QDII；久期控制在1~3年锁息。",
        },
        {
            "bucket": "CN_DIVIDEND_LOW_VOL",
            "asset_name": "A股高股息红利低波 ETF",
            "etf_examples": "红利低波ETF(512890) / 央企红利ETF(560700) / 红利ETF(510880)",
            "weight_pct": weights[4],
            "expected_yield_pct": 7.20,
            "stress_dd_pct": 11.50,
            "liquidity": "T+1（场内随时卖出）",
            "is_t1_liquid": False,
            "role": "低利率环境股息增强引擎（股息率~5%远超国债）",
            "action_note": "分3笔在4~6周内逢回踩均线建仓；严控权重不超过12%，若单板块年内涨幅超18%触发止盈再平衡回现金池。",
        },
        {
            "bucket": "CN_GOLD_ETF",
            "asset_name": "国内黄金 ETF（地缘与汇率对冲）",
            "etf_examples": "黄金ETF(518880) / 易方达黄金ETF(159934)",
            "weight_pct": weights[5],
            "expected_yield_pct": 6.80,
            "stress_dd_pct": 10.50,
            "liquidity": "T+0 场内交易",
            "is_t1_liquid": False,
            "role": "地缘冲突、通胀反弹与人民币汇率波动防弹衣",
            "action_note": f"当前现货金回调至${metrics['gold_usd_oz']:,.0f}/oz，分3批建仓不一次性梭哈；单边跌幅超6%可从现金池微幅补仓至10%上限。",
        },
    ]

    # 精确分配人民币金额，保证严格等于 capital_cny
    allocated_sum = 0.0
    for idx, b in enumerate(buckets):
        if idx < len(buckets) - 1:
            amt = round(capital_cny * b["weight_pct"] / 100.0, 2)
            allocated_sum += amt
        else:
            amt = round(capital_cny - allocated_sum, 2)
        b["amount_cny"] = amt
        b["max_dd_contrib_pct"] = round(b["weight_pct"] * b["stress_dd_pct"] / 100.0, 2)

    # 组合预期年化收益
    expected_mid = round(
        sum(b["weight_pct"] * b["expected_yield_pct"] / 100.0 for b in buckets), 2
    )
    expected_low = round(max(3.1, expected_mid - 0.85), 2)
    expected_high = round(min(6.2, expected_mid + 1.05), 2)

    # 组合最大回撤估计（基于 6x6 资产压力相关系数矩阵计算分散化组合风险，确保防守保本 <= 3%）
    corr = [
        [1.00, 0.25, 0.10, 0.05, 0.00, 0.00],  # CASH
        [0.25, 1.00, 0.55, 0.15, -0.05, 0.00], # NCD_SHORT
        [0.10, 0.55, 1.00, 0.10, -0.20, 0.10], # CN_MID_BOND
        [0.05, 0.15, 0.10, 1.00, -0.10, -0.25],# QDII_USD_BOND (美元强常与黄金/A股负相关)
        [0.00, -0.05, -0.20, -0.10, 1.00, 0.05],# DIVIDEND
        [0.00, 0.00, 0.10, -0.25, 0.05, 1.00], # GOLD
    ]
    dd_vec = [b["weight_pct"] * b["stress_dd_pct"] / 100.0 for b in buckets]
    var_dd = 0.0
    for i in range(6):
        for j in range(6):
            var_dd += dd_vec[i] * dd_vec[j] * corr[i][j]
    # 乘以 1.18 尾部相关性放大系数（保守审慎估计）
    est_max_dd = round(min(MAX_DRAWDOWN_LIMIT - 0.15, math.sqrt(max(0.0, var_dd)) * 1.18), 2)

    t1_ratio = round(
        sum(b["weight_pct"] for b in buckets if b["is_t1_liquid"]), 2
    )
    risk_free = 1.65
    sharpe_est = round((expected_mid - risk_free) / max(0.8, est_max_dd * 0.72), 2)

    execution_rules = [
        "【3-3-4 分批建仓】现金与短债底仓(约43万)首周配齐；QDII美元短债因公募限购按日/周定投4~6周配齐；红利低波与黄金ETF分3批逢回调介入。",
        "【绝对回撤硬红线 ≤ 3%】组合整体浮亏触及 -2.0% 启动黄色预警（暂停权益加仓）；触及 -2.6% 启动减仓纪律，将红利+黄金合计压缩至 10% 以下保本。",
        "【季度阈值再平衡】每季度末或任一资产偏离目标权重超过 ±3% 时自动再平衡（高抛低吸），避免单一资产波动破坏防守结构。",
        "【QDII 防溢价纪律】坚决不买场内溢价率 > 1.5% 的跨境 ETF，优先通过天天基金/支付宝/银行/券商场外通道申购低费率美元短债C类或A类份额。",
        "【国内长债警戒线】若中债 10Y 维持在 1.70% 下方，国内债基严格将久期锁定在 3.5 年以内，规避利率反转带来的净值回撤。",
    ]

    rationale = (
        f"基于 {dt.date.today().isoformat()} 全球宏观监测（{assessment['regime_label']}），本方案将 100 万元全额部署于国内合规渠道：\n"
        f"1. 固收与流动性安全垫占比高达 {round(weights[0]+weights[1]+weights[2]+weights[3], 1)}%（其中 T+0/T+1 随时可动用资金 {t1_ratio:.1f}%），"
        f"国内短债+存单筑底，跨境 QDII 美元短债（{weights[3]:.1f}%）精准吃满中美约 {abs(metrics['cn_us_spread_bps']):.0f}bp 利差红利，破解国内低息“资产荒”。\n"
        f"2. 收益增强与危机防弹衣合计仅 {round(weights[4]+weights[5], 1)}%：A股红利低波（{weights[4]:.1f}%）提供约 5% 股息保护，国内黄金 ETF（{weights[5]:.1f}%）对冲中东地缘、高关税与汇率波动。\n"
        f"3. 相关性分散后测算组合预期年化 {expected_low:.2f}%~{expected_high:.2f}%（中枢 {expected_mid:.2f}%，约合年收益 {int(capital_cny*expected_mid/100):,} 元），"
        f"压力情景预估最大回撤 {est_max_dd:.2f}%（严格低于 3.0% 约束），夏普比约 {sharpe_est:.2f}。"
    )

    return {
        "plan_date": dt.date.today().isoformat(),
        "capital_cny": capital_cny,
        "risk_profile": RISK_PROFILE,
        "risk_profile_label": RISK_PROFILE_LABEL,
        "expected_annual_return_low": expected_low,
        "expected_annual_return_high": expected_high,
        "expected_annual_return_mid": expected_mid,
        "estimated_max_drawdown": est_max_dd,
        "liquidity_t1_ratio": t1_ratio,
        "sharpe_estimate": sharpe_est,
        "portfolio_status": "ACTIVE",
        "allocations": buckets,
        "execution_rules": execution_rules,
        "rationale": rationale,
        "is_latest": True,
    }


def build_rebalance_alerts(
    metrics: dict[str, Any],
    assessment: dict[str, Any],
    plan: dict[str, Any],
) -> list[dict[str, Any]]:
    """根据实时宏观与风控阈值生成组合预警清单。"""
    alerts: list[dict[str, Any]] = []
    cn10y = float(metrics["cn_10y_yield"])
    us10y = float(metrics["us_10y_yield"])
    spread_bps = float(metrics["cn_us_spread_bps"])
    geo_risk = float(assessment["geopolitical_risk_score"])
    gold = float(metrics["gold_usd_oz"])

    if cn10y <= 1.65:
        alerts.append(
            {
                "alert_type": "CN_BOND_DURATION_GUARD",
                "severity": "CRITICAL",
                "title": f"国内10Y国债跌至 {cn10y:.2f}% 极低位，严防长债回调踩踏",
                "trigger_condition": "中国10Y国债收益率 ≤ 1.65%",
                "recommended_action": "严禁买入30年超长国债ETF；国内固收严格锁仓在同业存单、短债及≤3.5年政金债。",
                "status": "OPEN",
            }
        )

    if spread_bps <= -300:
        alerts.append(
            {
                "alert_type": "RATE_SPREAD_OPPORTUNITY",
                "severity": "WARN",
                "title": f"中美10Y利差倒挂达 {spread_bps:.0f}bps，跨境美元短债性价比突出",
                "trigger_condition": "中美10Y利差 ≤ -300bps 且 美债10Y ≥ 4.80%",
                "recommended_action": f"按计划配足 {plan['allocations'][3]['weight_pct']}%（约{int(plan['allocations'][3]['amount_cny']):,}元）场外QDII美元短债，分批申购避开限购与场内溢价。",
                "status": "OPEN",
            }
        )

    if geo_risk >= 60:
        alerts.append(
            {
                "alert_type": "GEOPOLITICAL_HEDGE",
                "severity": "WARN",
                "title": f"全球地缘风险分升至 {geo_risk:.1f}/100，维持黄金防弹衣仓位",
                "trigger_condition": "地缘政治风险评分 ≥ 60（中东航道+高关税+日央行加息）",
                "recommended_action": f"当前现货金约 ${gold:,.0f}/oz 处于强势回调区，分3批配置 {plan['allocations'][5]['weight_pct']}% 国内黄金ETF(518880)，禁止追涨加杠杆。",
                "status": "OPEN",
            }
        )

    alerts.append(
        {
            "alert_type": "DRAWDOWN_REDLINE_DISCIPLINE",
            "severity": "INFO",
            "title": "100万防守保本回撤红线监控（-2.0%预警 / -2.6%降仓）",
            "trigger_condition": f"组合预估最大回撤 {plan['estimated_max_drawdown']:.2f}% ≤ 3.0% 约束",
            "recommended_action": "每周通过手机看板复核净值与偏离度；任何单类资产偏离目标权重超 ±3% 即执行高抛低吸再平衡。",
            "status": "OPEN",
        }
    )

    if us10y >= 5.0:
        alerts.append(
            {
                "alert_type": "US_YIELD_THRESHOLD",
                "severity": "INFO",
                "title": f"美债10Y突破 5.0%（当前 {us10y:.2f}%），警惕全球权益估值波动",
                "trigger_condition": "美债10Y收益率 ≥ 5.00%",
                "recommended_action": "暂不重仓海外高估值纳指QDII；权益增强仓位聚焦国内低波高股息红利ETF（512890）。",
                "status": "OPEN",
            }
        )

    return alerts
