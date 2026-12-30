"""可选大模型宏观研报增强器（优先 Gemini 无 grounding，支持 DeepSeek 回退，无 Key 时自动跳过）。"""

from __future__ import annotations

import json
import os
import urllib.error
import urllib.request
from typing import Any

# 遵循用户规则：优先轻量 Gemini（gemini-3.5-flash-lite / gemini-4-hydrogen），不开启 google_search grounding
DEFAULT_GEMINI_CANDIDATES = [
    "gemini-3.5-flash-lite",
    "gemini-3.8-flash",
    "gemini-4-hydrogen",
]


def _call_gemini(prompt: str) -> tuple[str | None, str | None]:
    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    if not api_key:
        return None, None

    custom_model = os.getenv("GEMINI_MODEL", "").strip()
    candidates = [custom_model] if custom_model else list(DEFAULT_GEMINI_CANDIDATES)

    payload = {
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {
            "temperature": 0.25,
            "maxOutputTokens": 1024,
        },
    }
    raw_body = json.dumps(payload).encode("utf-8")

    for model in candidates:
        url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
        req = urllib.request.Request(
            url,
            data=raw_body,
            headers={
                "Content-Type": "application/json",
                "x-goog-api-key": api_key,
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=25) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                candidates_arr = data.get("candidates") or []
                if not candidates_arr:
                    print(f"[WARN] Gemini ({model}) 无候选返回，尝试下一模型")
                    continue
                parts = candidates_arr[0].get("content", {}).get("parts", [])
                # 排除思考片段(thought=True)，只取正式输出文本
                text = "".join(
                    p.get("text", "") for p in parts if not p.get("thought")
                ).strip()
                if text:
                    print(f"[OK] Gemini 宏观点评生成成功 ({model}, {len(text)} 字)")
                    return text, model
        except urllib.error.HTTPError as exc:
            err_msg = exc.read().decode("utf-8", errors="ignore")[:220]
            print(f"[WARN] Gemini ({model}) HTTP {exc.code}: {err_msg}")
        except Exception as exc:
            print(f"[WARN] Gemini ({model}) 调用异常: {exc}")

    return None, None


def _call_deepseek(prompt: str) -> str | None:
    api_key = os.getenv("DEEPSEEK_API_KEY", "").strip()
    if not api_key:
        return None
    url = "https://api.deepseek.com/chat/completions"
    payload = {
        "model": os.getenv("DEEPSEEK_MODEL", "deepseek-chat"),
        "messages": [
            {
                "role": "system",
                "content": "你是服务中国大陆个人投资者的首席宏观与固收资产配置专家，输出简洁直接、严谨保守。",
            },
            {"role": "user", "content": prompt},
        ],
        "temperature": 0.25,
        "max_tokens": 500,
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {api_key}",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=25) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            return data["choices"][0]["message"]["content"].strip() or None
    except Exception as exc:
        print(f"[WARN] DeepSeek 调用异常: {exc}")
        return None


def enhance_summary_if_configured(
    metrics: dict[str, Any],
    assessment: dict[str, Any],
    plan: dict[str, Any],
    events: list[dict[str, Any]],
) -> tuple[str, str]:
    """若配置了 GEMINI_API_KEY 或 DEEPSEEK_API_KEY，则生成 AI 深度点评；否则返回确定性规则研判。"""
    if not os.getenv("GEMINI_API_KEY") and not os.getenv("DEEPSEEK_API_KEY"):
        return assessment["executive_summary"], "quantitative-rule-engine"

    headlines = "; ".join(f"[{e['region']}]{e['title']}" for e in events[:5])
    alloc_str = ", ".join(
        f"{a['asset_name']}{a['weight_pct']}%" for a in plan["allocations"]
    )
    prompt = (
        f"请基于以下实时宏观数据，用简体中文写一段不超过220字的高密度宏观与100万防守保本理财核心结论"
        f"（目标年化3.5%-5.5%，最大回撤≤3%，国内合规渠道）：\n"
        f"- 宏观周期：{assessment['regime_label']}，宏观风险分{assessment['macro_risk_score']}，地缘风险分{assessment['geopolitical_risk_score']}\n"
        f"- 关键指标：美联储{metrics['fed_rate_upper']}%，美债10Y {metrics['us_10y_yield']}%，中债10Y {metrics['cn_10y_yield']}%，"
        f"中美利差{metrics['cn_us_spread_bps']}bps，欧央行{metrics['ecb_deposit_rate']}%，日央行{metrics['boj_policy_rate']}%，黄金${metrics['gold_usd_oz']}/oz\n"
        f"- 重点动态：{headlines}\n"
        f"- 量化模型当前配置：{alloc_str}（预期年化{plan['expected_annual_return_mid']}%，预估最大回撤{plan['estimated_max_drawdown']}%）\n"
        f"请直接输出结论，不客套，突出最大风险点与最关键执行动作。"
    )

    ai_text, used_model = _call_gemini(prompt)
    if ai_text:
        return ai_text, f"gemini:{used_model}"

    ai_text = _call_deepseek(prompt)
    if ai_text:
        return ai_text, "deepseek-enhanced"

    return assessment["executive_summary"], "quantitative-rule-engine"
