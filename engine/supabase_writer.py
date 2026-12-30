"""Supabase REST API 写入器（仅使用 service_role 密钥，零第三方依赖）。"""

from __future__ import annotations

import json
import os
import urllib.error
import urllib.parse
import urllib.request
from typing import Any

from config import DEFAULT_SUPABASE_URL


class SupabaseWriter:
    def __init__(self, url: str | None = None, service_key: str | None = None) -> None:
        self.url = (url or DEFAULT_SUPABASE_URL).rstrip("/")
        self.service_key = (service_key or os.getenv("SUPABASE_SERVICE_ROLE_KEY", "")).strip()
        if not self.service_key:
            raise RuntimeError("缺少 SUPABASE_SERVICE_ROLE_KEY 环境变量，无法写入 Supabase。")

    def _request(
        self,
        method: str,
        path: str,
        payload: Any = None,
        prefer: str = "return=representation",
    ) -> Any:
        endpoint = f"{self.url}/rest/v1/{path.lstrip('/')}"
        headers = {
            "apikey": self.service_key,
            "Authorization": f"Bearer {self.service_key}",
            "Content-Type": "application/json",
            "Prefer": prefer,
        }
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
        req = urllib.request.Request(endpoint, data=body, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=20) as resp:
                raw = resp.read().decode("utf-8")
                return json.loads(raw) if raw.strip() else []
        except urllib.error.HTTPError as exc:
            err_body = exc.read().decode("utf-8", errors="ignore")
            raise RuntimeError(f"Supabase {method} {path} 失败 ({exc.code}): {err_body}") from exc

    def publish_bundle(self, bundle: dict[str, Any]) -> dict[str, Any]:
        # 1. 写入宏观监测快照
        snap_rows = self._request("POST", "wealth_macro_snapshots", bundle["snapshot"])
        snapshot_id = snap_rows[0]["id"]

        # 2. 幂等写入地缘政治动态（按 event_key 去重）
        events = bundle["events"]
        if events:
            self._request(
                "POST",
                "wealth_geopolitical_events?on_conflict=event_key",
                events,
                prefer="resolution=merge-duplicates,return=minimal",
            )

        # 3. 将历史最新方案标记为 is_latest=false，再插入新方案
        self._request(
            "PATCH",
            "wealth_allocation_plans?is_latest=eq.true",
            {"is_latest": False},
            prefer="return=minimal",
        )
        plan_payload = dict(bundle["plan"])
        plan_payload["snapshot_id"] = snapshot_id
        plan_rows = self._request("POST", "wealth_allocation_plans", plan_payload)
        plan_id = plan_rows[0]["id"]

        # 4. 关闭旧 OPEN 预警并写入本期预警
        self._request(
            "PATCH",
            "wealth_rebalance_alerts?status=eq.OPEN",
            {"status": "RESOLVED"},
            prefer="return=minimal",
        )
        alerts = [dict(a, plan_id=plan_id) for a in bundle["alerts"]]
        if alerts:
            self._request("POST", "wealth_rebalance_alerts", alerts, prefer="return=minimal")

        return {
            "snapshot_id": snapshot_id,
            "plan_id": plan_id,
            "events_count": len(events),
            "alerts_count": len(alerts),
        }
