#!/usr/bin/env python3
"""Macro Wealth Radar 主执行入口：采集全球宏观与地缘动态 -> 优化 100 万防守保本方案 -> 写入 Supabase。"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import sys
from pathlib import Path

# 确保直接运行时可导入同级模块
ENGINE_DIR = Path(__file__).resolve().parent
if str(ENGINE_DIR) not in sys.path:
    sys.path.insert(0, str(ENGINE_DIR))

from config import CAPITAL_CNY
from data_fetcher import fetch_geopolitical_events, fetch_macro_indicators
from llm_analyst import enhance_summary_if_configured
from macro_model import (
    build_rebalance_alerts,
    compute_macro_assessment,
    optimize_defensive_portfolio,
)
from supabase_writer import SupabaseWriter


def generate_bundle(live: bool = True, capital_cny: float = CAPITAL_CNY) -> dict:
    metrics, sources = fetch_macro_indicators(live=live)
    events, geo_risk_score = fetch_geopolitical_events(live=live)
    assessment = compute_macro_assessment(metrics, geo_risk_score)
    plan = optimize_defensive_portfolio(metrics, assessment, capital_cny=capital_cny)
    summary_text, analyst_mode = enhance_summary_if_configured(metrics, assessment, plan, events)
    alerts = build_rebalance_alerts(metrics, assessment, plan)

    snapshot = {
        "snapshot_date": dt.date.today().isoformat(),
        "regime": assessment["regime"],
        "regime_label": assessment["regime_label"],
        "macro_risk_score": assessment["macro_risk_score"],
        "geopolitical_risk_score": assessment["geopolitical_risk_score"],
        "fed_rate_upper": metrics["fed_rate_upper"],
        "us_10y_yield": metrics["us_10y_yield"],
        "cn_10y_yield": metrics["cn_10y_yield"],
        "cn_lpr_1y": metrics["cn_lpr_1y"],
        "ecb_deposit_rate": metrics["ecb_deposit_rate"],
        "boj_policy_rate": metrics["boj_policy_rate"],
        "usdcny_rate": metrics["usdcny_rate"],
        "gold_usd_oz": metrics["gold_usd_oz"],
        "dxy_index": metrics["dxy_index"],
        "vix_index": metrics["vix_index"],
        "cn_us_spread_bps": metrics["cn_us_spread_bps"],
        "country_metrics": assessment["country_metrics"],
        "executive_summary": summary_text,
        "data_source": f"{','.join(sources[:4])}|{analyst_mode}",
    }

    return {
        "generated_at": dt.datetime.now(dt.timezone.utc).isoformat(),
        "snapshot": snapshot,
        "events": events,
        "plan": plan,
        "alerts": alerts,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Macro Wealth Radar 全球宏观监测与100万防守理财引擎")
    parser.add_argument("--offline", action="store_true", help="离线模式（仅使用核验基线数据）")
    parser.add_argument("--push", action="store_true", help="将最新分析结果写入 Supabase")
    parser.add_argument("--output", type=str, default="", help="将生成的完整 JSON 写入指定文件")
    parser.add_argument("--capital", type=float, default=CAPITAL_CNY, help="理财本金（元，默认 1000000）")
    args = parser.parse_args()

    bundle = generate_bundle(live=not args.offline, capital_cny=args.capital)

    if args.output:
        out_path = Path(args.output)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(json.dumps(bundle, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"[OK] 已导出分析结果到 {out_path}")

    snap = bundle["snapshot"]
    plan = bundle["plan"]
    print(f"=== Macro Wealth Radar ({snap['snapshot_date']}) ===")
    print(f"宏观周期: {snap['regime_label']} | 宏观风险分: {snap['macro_risk_score']} | 地缘风险分: {snap['geopolitical_risk_score']}")
    print(
        f"预期年化: {plan['expected_annual_return_low']}%~{plan['expected_annual_return_high']}% "
        f"(中枢 {plan['expected_annual_return_mid']}%) | 预估最大回撤: {plan['estimated_max_drawdown']}% | "
        f"T+1流动性: {plan['liquidity_t1_ratio']}%"
    )
    for item in plan["allocations"]:
        print(f"  - {item['asset_name']}: {item['weight_pct']}% (¥{item['amount_cny']:,.0f}) | 预期 {item['expected_yield_pct']}%")

    if args.push:
        writer = SupabaseWriter()
        res = writer.publish_bundle(bundle)
        print(f"[OK] 已成功录入 Supabase: {json.dumps(res, ensure_ascii=False)}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
