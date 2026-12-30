package com.macrowealth.radar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 轻量零依赖 Supabase PostgREST 只读客户端。
 * 仅使用 publishable key 执行 SELECT（数据库端 RLS 已严格禁止写入）。
 */
public class SupabaseClient {

    public static final String DEFAULT_URL = "https://izfqqdjrglsqxoikoqqy.supabase.co";
    public static final String DEFAULT_PUBLISHABLE_KEY = "sb_publishable__41nf1lc09obB7v2Vm00lg_qGGvsYKw";

    public static class DashboardBundle {
        public JSONObject snapshot;
        public JSONObject plan;
        public JSONArray events;
        public JSONArray alerts;
        public String syncedAt;
        public boolean fromCache;

        public String toJsonString() throws Exception {
            JSONObject root = new JSONObject();
            root.put("snapshot", snapshot != null ? snapshot : new JSONObject());
            root.put("plan", plan != null ? plan : new JSONObject());
            root.put("events", events != null ? events : new JSONArray());
            root.put("alerts", alerts != null ? alerts : new JSONArray());
            root.put("syncedAt", syncedAt != null ? syncedAt : "");
            return root.toString();
        }

        public static DashboardBundle fromJsonString(String raw, boolean cached) throws Exception {
            JSONObject root = new JSONObject(raw);
            DashboardBundle b = new DashboardBundle();
            b.snapshot = root.optJSONObject("snapshot");
            b.plan = root.optJSONObject("plan");
            b.events = root.optJSONArray("events");
            b.alerts = root.optJSONArray("alerts");
            b.syncedAt = root.optString("syncedAt", "");
            b.fromCache = cached;
            if (b.events == null) b.events = new JSONArray();
            if (b.alerts == null) b.alerts = new JSONArray();
            return b;
        }
    }

    private static JSONArray fetchArray(String baseUrl, String apiKey, String pathAndQuery) throws Exception {
        String cleanUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        URL url = new URL(cleanUrl + "/rest/v1/" + pathAndQuery);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);
        conn.setRequestProperty("apikey", apiKey);
        conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        conn.setRequestProperty("Accept", "application/json");

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
        }
        conn.disconnect();

        if (code < 200 || code >= 300) {
            throw new RuntimeException("HTTP " + code + ": " + sb);
        }
        return new JSONArray(sb.toString());
    }

    public static DashboardBundle fetchLatest(String baseUrl, String apiKey) throws Exception {
        JSONArray snaps = fetchArray(baseUrl, apiKey, "wealth_macro_snapshots?select=*&order=snapshot_date.desc,created_at.desc&limit=1");
        JSONArray plans = fetchArray(baseUrl, apiKey, "wealth_allocation_plans?select=*&is_latest=eq.true&order=created_at.desc&limit=1");
        JSONArray events = fetchArray(baseUrl, apiKey, "wealth_geopolitical_events?select=*&order=published_at.desc&limit=15");
        JSONArray alerts = fetchArray(baseUrl, apiKey, "wealth_rebalance_alerts?select=*&status=eq.OPEN&order=created_at.desc&limit=12");

        DashboardBundle b = new DashboardBundle();
        b.snapshot = snaps.length() > 0 ? snaps.getJSONObject(0) : new JSONObject();
        b.plan = plans.length() > 0 ? plans.getJSONObject(0) : new JSONObject();
        b.events = events;
        b.alerts = alerts;
        b.fromCache = false;
        b.syncedAt = java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT
        ).format(new java.util.Date());
        return b;
    }

    /**
     * 首次离线兜底快照（与 2026-12-30 首期 Supabase 数据同步，确保断网也能打开看板）。
     */
    public static DashboardBundle buildOfflineFallback() {
        try {
            String fallback = "{"
                    + "\"syncedAt\":\"离线内置快照 (2026-12-30)\","
                    + "\"snapshot\":{"
                    + "  \"snapshot_date\":\"2026-12-30\","
                    + "  \"regime_label\":\"全球紧缩分化·国内低息防波期\","
                    + "  \"macro_risk_score\":66.76,"
                    + "  \"geopolitical_risk_score\":68.92,"
                    + "  \"fed_rate_upper\":4.25,\"us_10y_yield\":5.05,\"cn_10y_yield\":1.53,"
                    + "  \"cn_lpr_1y\":3.00,\"ecb_deposit_rate\":2.75,\"boj_policy_rate\":1.50,"
                    + "  \"usdcny_rate\":7.2850,\"gold_usd_oz\":3540.0,\"dxy_index\":107.8,\"vix_index\":17.6,"
                    + "  \"cn_us_spread_bps\":-352.0,"
                    + "  \"executive_summary\":\"当前处于全球紧缩分化·国内低息防波期，美债10Y升至5.05%而中债10Y仅1.53%（中美利差-352bps）。100万防守保本策略严控国内债久期，借道QDII美元短债锁息，并搭配红利低波与黄金ETF防波。\","
                    + "  \"country_metrics\":{"
                    + "    \"US\":{\"name\":\"美国\",\"policy_rate\":\"4.00%-4.25%\",\"bond_10y\":\"5.05%\",\"stance\":\"偏鹰紧缩\",\"risk_level\":\"高利率压力\",\"note\":\"美债5%上方，美元短债票息优势突出。\"},"
                    + "    \"CN\":{\"name\":\"中国\",\"policy_rate\":\"LPR 1Y 3.00%\",\"bond_10y\":\"1.53%\",\"stance\":\"稳健偏松·防长债过热\",\"risk_level\":\"低息久期拥挤\",\"note\":\"严禁低位重仓超长国债，短债+红利为主。\"},"
                    + "    \"EU\":{\"name\":\"欧元区\",\"policy_rate\":\"存款利率 2.75%\",\"bond_10y\":\"2.75%-3.10%\",\"stance\":\"防御性紧缩\",\"risk_level\":\"能源通胀敏感\",\"note\":\"能源成本传导推升小幅加息。\"},"
                    + "    \"JP\":{\"name\":\"日本\",\"policy_rate\":\"1.50%\",\"bond_10y\":\"1.65%-1.85%\",\"stance\":\"货币正常化加息\",\"risk_level\":\"套息平仓扰动\",\"note\":\"利率创1995年以来新高，关注跨市场流动性。\"}"
                    + "  }"
                    + "},"
                    + "\"plan\":{"
                    + "  \"plan_date\":\"2026-12-30\",\"capital_cny\":1000000,"
                    + "  \"risk_profile_label\":\"防守保本型（年化3.5%-5.5%，回撤≤3%）\","
                    + "  \"expected_annual_return_low\":3.13,\"expected_annual_return_high\":5.03,\"expected_annual_return_mid\":3.98,"
                    + "  \"estimated_max_drawdown\":1.81,\"liquidity_t1_ratio\":55.0,\"sharpe_estimate\":1.79,"
                    + "  \"rationale\":\"81%固收与流动性安全垫筑底（T+1流动性55%），26%国内合规QDII美元短债捕获中美352bp利差，10%红利低波+9%黄金ETF增强收益与对冲尾部风险。\","
                    + "  \"execution_rules\":[\"3-3-4分批建仓，QDII美元短债按日/周定投化解限购\",\"组合浮亏-2.0%预警、-2.6%压降权益黄金至10%以下\",\"每季度或偏离±3%执行再平衡\"],"
                    + "  \"allocations\":["
                    + "    {\"asset_name\":\"现金与货币流动性池\",\"etf_examples\":\"银华日利(511880) / 货币基金\",\"weight_pct\":16.0,\"amount_cny\":160000,\"expected_yield_pct\":1.65,\"liquidity\":\"T+0/T+1\",\"role\":\"应急金+回调干粉\",\"action_note\":\"一次性配置到位\"},"
                    + "    {\"asset_name\":\"同业存单与超短债底仓\",\"etf_examples\":\"同业存单AAA指数 / 短融ETF(511360)\",\"weight_pct\":27.0,\"amount_cny\":270000,\"expected_yield_pct\":2.35,\"liquidity\":\"T+1\",\"role\":\"零信用下沉压舱石\",\"action_note\":\"严禁下沉弱资质信用债\"},"
                    + "    {\"asset_name\":\"中短久期利率与政金债\",\"etf_examples\":\"政金债券ETF(511520) / 国债ETF(511010)\",\"weight_pct\":12.0,\"amount_cny\":120000,\"expected_yield_pct\":2.68,\"liquidity\":\"T+0/T+1\",\"role\":\"国内短中久期票息\",\"action_note\":\"久期≤3.5年，禁买30年超长债\"},"
                    + "    {\"asset_name\":\"QDII美元短债/海外高息固收\",\"etf_examples\":\"场外公募QDII美元短债人民币份额\",\"weight_pct\":26.0,\"amount_cny\":260000,\"expected_yield_pct\":5.50,\"liquidity\":\"T+2~T+3\",\"role\":\"核心高息引擎（吃中美利差）\",\"action_note\":\"场外分批定投，严禁追高溢价场内QDII\"},"
                    + "    {\"asset_name\":\"A股高股息红利低波ETF\",\"etf_examples\":\"红利低波ETF(512890) / 央企红利(560700)\",\"weight_pct\":10.0,\"amount_cny\":100000,\"expected_yield_pct\":7.20,\"liquidity\":\"T+1\",\"role\":\"高股息收益增强\",\"action_note\":\"分3批逢回踩建仓，严控≤12%\"},"
                    + "    {\"asset_name\":\"国内黄金ETF（地缘对冲）\",\"etf_examples\":\"黄金ETF(518880) / 159934\",\"weight_pct\":9.0,\"amount_cny\":90000,\"expected_yield_pct\":6.80,\"liquidity\":\"T+0\",\"role\":\"地缘冲突与汇率防弹衣\",\"action_note\":\"回调分3批低吸，上限10%\"}"
                    + "  ]"
                    + "},"
                    + "\"events\":[],"
                    + "\"alerts\":[]"
                    + "}";
            return DashboardBundle.fromJsonString(fallback, true);
        } catch (Exception e) {
            DashboardBundle b = new DashboardBundle();
            b.snapshot = new JSONObject();
            b.plan = new JSONObject();
            b.events = new JSONArray();
            b.alerts = new JSONArray();
            b.fromCache = true;
            return b;
        }
    }
}
