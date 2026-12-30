package com.macrowealth.radar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 宏观理财雷达 - 原生无 Gradle Android 看板（适配红米 K70 / HyperOS Android 14-15）
 * 功能：100万防守保本配置、全球宏观仪表盘、各国金融政治动态、风控再平衡预警。
 */
public class MainActivity extends Activity {

    private static final String PREFS = "macro_wealth_prefs";
    private static final String KEY_CACHE = "cached_bundle_json";
    private static final String KEY_URL = "supabase_url";
    private static final String KEY_API = "supabase_key";

    private static final int BG_DARK = Color.parseColor("#0B101B");
    private static final int BG_CARD = Color.parseColor("#131C2E");
    private static final int BG_SUBCARD = Color.parseColor("#19243B");
    private static final int BORDER_COL = Color.parseColor("#253452");
    private static final int TEXT_MAIN = Color.parseColor("#F8FAFC");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");
    private static final int GOLD = Color.parseColor("#F5B942");
    private static final int GREEN = Color.parseColor("#10B981");
    private static final int BLUE = Color.parseColor("#38BDF8");
    private static final int RED = Color.parseColor("#EF4444");
    private static final int AMBER = Color.parseColor("#F59E0B");
    private static final int PURPLE = Color.parseColor("#A78BFA");

    private static final int[] SLICE_COLORS = new int[] {
            Color.parseColor("#38BDF8"), // 现金
            Color.parseColor("#10B981"), // 存单短债
            Color.parseColor("#6366F1"), // 中短利率债
            Color.parseColor("#F5B942"), // QDII美元短债
            Color.parseColor("#F43F5E"), // 红利低波
            Color.parseColor("#EAB308")  // 黄金ETF
    };

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final DecimalFormat moneyFmt = new DecimalFormat("#,##0");

    private SharedPreferences prefs;
    private SupabaseClient.DashboardBundle bundle;
    private int currentTab = 0;

    private TextView statusLabel;
    private TextView refreshBtn;
    private LinearLayout contentContainer;
    private final TextView[] tabViews = new TextView[4];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        loadCachedOrFallback();
        buildRootUi();
        renderCurrentTab();
        syncFromSupabase(false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable roundedBox(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            d.setStroke(dp(1), strokeColor);
        }
        return d;
    }

    private void loadCachedOrFallback() {
        String cached = prefs.getString(KEY_CACHE, null);
        if (!TextUtils.isEmpty(cached)) {
            try {
                bundle = SupabaseClient.DashboardBundle.fromJsonString(cached, true);
                return;
            } catch (Exception ignored) {
            }
        }
        bundle = SupabaseClient.buildOfflineFallback();
    }

    private void buildRootUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 顶部标题栏
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(14), dp(10));
        header.setBackgroundColor(Color.parseColor("#0F172A"));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleBox.setLayoutParams(tbLp);

        TextView appTitle = makeText("宏观理财雷达 · 100万防守看板", 18, TEXT_MAIN, true);
        statusLabel = makeText("准备连接 Supabase...", 11, TEXT_MUTED, false);
        titleBox.addView(appTitle);
        titleBox.addView(statusLabel);

        TextView cfgBtn = makeActionChip("配置", Color.parseColor("#1E293B"), TEXT_MUTED);
        cfgBtn.setOnClickListener(v -> showConfigDialog());

        refreshBtn = makeActionChip("刷新", Color.parseColor("#1D3557"), BLUE);
        LinearLayout.LayoutParams rfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rfLp.leftMargin = dp(8);
        refreshBtn.setLayoutParams(rfLp);
        refreshBtn.setOnClickListener(v -> syncFromSupabase(true));

        header.addView(titleBox);
        header.addView(cfgBtn);
        header.addView(refreshBtn);
        root.addView(header);

        // 主滚动内容区
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(scLp);

        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(contentContainer);
        root.addView(scroll);

        // 底部四标签导航栏
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Color.parseColor("#111827"));
        navBar.setPadding(dp(6), dp(8), dp(6), dp(10));

        String[] labels = new String[] {"100万配置", "全球宏观", "政治动态", "风控预警"};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = dp(3);
            lp.rightMargin = dp(3);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> {
                currentTab = idx;
                updateNavStyles();
                renderCurrentTab();
            });
            tabViews[i] = tv;
            navBar.addView(tv);
        }
        root.addView(navBar);

        updateNavStyles();
        setContentView(root);
    }

    private TextView makeActionChip(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        tv.setBackground(roundedBox(bg, BORDER_COL, 14));
        return tv;
    }

    private void updateNavStyles() {
        for (int i = 0; i < tabViews.length; i++) {
            boolean active = (i == currentTab);
            tabViews[i].setTextColor(active ? BG_DARK : TEXT_MUTED);
            tabViews[i].setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tabViews[i].setBackground(roundedBox(active ? GOLD : Color.TRANSPARENT, 0, 12));
        }
    }

    private void syncFromSupabase(boolean showToast) {
        String url = prefs.getString(KEY_URL, SupabaseClient.DEFAULT_URL);
        String key = prefs.getString(KEY_API, SupabaseClient.DEFAULT_PUBLISHABLE_KEY);
        statusLabel.setText("正在同步 Supabase 最新监测数据...");
        refreshBtn.setEnabled(false);

        executor.execute(() -> {
            try {
                SupabaseClient.DashboardBundle fresh = SupabaseClient.fetchLatest(url, key);
                prefs.edit().putString(KEY_CACHE, fresh.toJsonString()).apply();
                mainHandler.post(() -> {
                    bundle = fresh;
                    refreshBtn.setEnabled(true);
                    statusLabel.setText("Supabase 已同步 · " + fresh.syncedAt);
                    renderCurrentTab();
                    if (showToast) {
                        Toast.makeText(this, "已更新最新宏观与理财方案", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    refreshBtn.setEnabled(true);
                    statusLabel.setText("离线缓存模式 · " + (bundle != null ? bundle.syncedAt : ""));
                    if (showToast) {
                        Toast.makeText(this, "同步失败，已展示本地缓存：" + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showConfigDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(8));

        EditText urlInput = new EditText(this);
        urlInput.setHint("Supabase Project URL");
        urlInput.setText(prefs.getString(KEY_URL, SupabaseClient.DEFAULT_URL));

        EditText keyInput = new EditText(this);
        keyInput.setHint("Supabase Publishable / Anon Key (只读)");
        keyInput.setText(prefs.getString(KEY_API, SupabaseClient.DEFAULT_PUBLISHABLE_KEY));

        box.addView(urlInput);
        box.addView(keyInput);

        new AlertDialog.Builder(this)
                .setTitle("Supabase 只读数据源设置")
                .setView(box)
                .setPositiveButton("保存并同步", (d, w) -> {
                    prefs.edit()
                            .putString(KEY_URL, urlInput.getText().toString().trim())
                            .putString(KEY_API, keyInput.getText().toString().trim())
                            .apply();
                    syncFromSupabase(true);
                })
                .setNeutralButton("恢复默认", (d, w) -> {
                    prefs.edit()
                            .putString(KEY_URL, SupabaseClient.DEFAULT_URL)
                            .putString(KEY_API, SupabaseClient.DEFAULT_PUBLISHABLE_KEY)
                            .apply();
                    syncFromSupabase(true);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void renderCurrentTab() {
        contentContainer.removeAllViews();
        if (bundle == null) return;
        if (currentTab == 0) {
            renderPortfolioTab();
        } else if (currentTab == 1) {
            renderMacroTab();
        } else if (currentTab == 2) {
            renderEventsTab();
        } else {
            renderAlertsTab();
        }
    }

    private void renderPortfolioTab() {
        JSONObject plan = bundle.plan != null ? bundle.plan : new JSONObject();
        JSONObject snap = bundle.snapshot != null ? bundle.snapshot : new JSONObject();

        // 顶部核心卡片
        LinearLayout hero = makeCard();
        double capital = plan.optDouble("capital_cny", 1000000.0);
        double midRet = plan.optDouble("expected_annual_return_mid", 3.98);
        double lowRet = plan.optDouble("expected_annual_return_low", 3.13);
        double highRet = plan.optDouble("expected_annual_return_high", 5.03);
        double maxDd = plan.optDouble("estimated_max_drawdown", 1.81);
        double liq = plan.optDouble("liquidity_t1_ratio", 55.0);

        hero.addView(makeBadge(snap.optString("regime_label", "全球紧缩分化·国内低息防波期"), Color.parseColor("#1E293B"), GOLD));
        TextView capTv = makeText("¥ " + moneyFmt.format(capital), 28, TEXT_MAIN, true);
        capTv.setPadding(0, dp(8), 0, dp(2));
        hero.addView(capTv);
        hero.addView(makeText(plan.optString("risk_profile_label", "防守保本型（最大回撤 ≤ 3%）"), 12, TEXT_MUTED, false));

        // 3 个关键 KPI 指标列
        LinearLayout kpiRow = new LinearLayout(this);
        kpiRow.setOrientation(LinearLayout.HORIZONTAL);
        kpiRow.setPadding(0, dp(12), 0, dp(4));
        kpiRow.addView(makeKpiCell("预期年化", String.format("%.2f%%", midRet),
                String.format("%.1f%%~%.1f%%", lowRet, highRet), GOLD));
        kpiRow.addView(makeKpiCell("预估最大回撤", String.format("%.2f%%", maxDd), "约束 ≤ 3.0%", GREEN));
        kpiRow.addView(makeKpiCell("T+1 流动性", String.format("%.0f%%", liq),
                "¥" + moneyFmt.format(capital * liq / 100.0), BLUE));
        hero.addView(kpiRow);
        contentContainer.addView(hero);

        // 环形图 + 图例卡片
        JSONArray allocs = plan.optJSONArray("allocations");
        if (allocs != null && allocs.length() > 0) {
            LinearLayout chartCard = makeCard();
            chartCard.addView(makeText("资产配置结构（全国内合规渠道）", 15, TEXT_MAIN, true));

            LinearLayout chartRow = new LinearLayout(this);
            chartRow.setOrientation(LinearLayout.HORIZONTAL);
            chartRow.setGravity(Gravity.CENTER_VERTICAL);
            chartRow.setPadding(0, dp(10), 0, dp(6));

            AllocationDonutView donut = new AllocationDonutView(this);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(140), dp(140));
            donut.setLayoutParams(dLp);

            LinearLayout legend = new LinearLayout(this);
            legend.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams legLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            legLp.leftMargin = dp(12);
            legend.setLayoutParams(legLp);

            List<AllocationDonutView.Slice> slices = new ArrayList<>();
            for (int i = 0; i < allocs.length(); i++) {
                JSONObject item = allocs.optJSONObject(i);
                if (item == null) continue;
                int color = SLICE_COLORS[i % SLICE_COLORS.length];
                float w = (float) item.optDouble("weight_pct", 0.0);
                String name = item.optString("asset_name", "");
                slices.add(new AllocationDonutView.Slice(name, w, color));

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(3), 0, dp(3));

                View dot = new View(this);
                dot.setBackground(roundedBox(color, 0, 4));
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
                dotLp.rightMargin = dp(6);
                dot.setLayoutParams(dotLp);

                TextView lt = makeText(name, 11, TEXT_MAIN, false);
                lt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                lt.setMaxLines(1);
                lt.setEllipsize(TextUtils.TruncateAt.END);

                TextView wt = makeText(String.format("%.0f%%", w), 11, color, true);
                row.addView(dot);
                row.addView(lt);
                row.addView(wt);
                legend.addView(row);
            }
            donut.setData(slices, "年化 " + String.format("%.2f%%", midRet), "约¥" + moneyFmt.format(capital * midRet / 100.0) + "/年");
            chartRow.addView(donut);
            chartRow.addView(legend);
            chartCard.addView(chartRow);
            contentContainer.addView(chartCard);

            // 每一笔资产明细卡片
            for (int i = 0; i < allocs.length(); i++) {
                JSONObject item = allocs.optJSONObject(i);
                if (item == null) continue;
                int color = SLICE_COLORS[i % SLICE_COLORS.length];
                LinearLayout c = makeCard();

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView nm = makeText(item.optString("asset_name", ""), 15, TEXT_MAIN, true);
                nm.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView amt = makeText("¥" + moneyFmt.format(item.optDouble("amount_cny", 0)), 15, color, true);
                top.addView(nm);
                top.addView(amt);
                c.addView(top);

                TextView meta = makeText(
                        String.format("权重 %.1f%%  ·  预期年化 %.2f%%  ·  流动性 %s",
                                item.optDouble("weight_pct", 0),
                                item.optDouble("expected_yield_pct", 0),
                                item.optString("liquidity", "")),
                        12, color, false);
                meta.setPadding(0, dp(4), 0, dp(6));
                c.addView(meta);

                c.addView(makeText("参考标的：" + item.optString("etf_examples", ""), 12, TEXT_MAIN, false));
                TextView note = makeText("执行策略：" + item.optString("action_note", ""), 12, TEXT_MUTED, false);
                note.setPadding(0, dp(4), 0, 0);
                c.addView(note);
                contentContainer.addView(c);
            }
        }

        // 执行纪律与逻辑
        LinearLayout ruleCard = makeCard();
        ruleCard.addView(makeText("配置论证与风控纪律", 15, GOLD, true));
        TextView rat = makeText(plan.optString("rationale", ""), 12, TEXT_MAIN, false);
        rat.setPadding(0, dp(6), 0, dp(8));
        ruleCard.addView(rat);

        JSONArray rules = plan.optJSONArray("execution_rules");
        if (rules != null) {
            for (int i = 0; i < rules.length(); i++) {
                TextView r = makeText("• " + rules.optString(i, ""), 12, TEXT_MUTED, false);
                r.setPadding(0, dp(3), 0, dp(3));
                ruleCard.addView(r);
            }
        }
        contentContainer.addView(ruleCard);
    }

    private void renderMacroTab() {
        JSONObject snap = bundle.snapshot != null ? bundle.snapshot : new JSONObject();

        // 风险评分卡片
        LinearLayout scoreCard = makeCard();
        scoreCard.addView(makeText("全球宏观周期 · " + snap.optString("snapshot_date", ""), 13, TEXT_MUTED, false));
        TextView reg = makeText(snap.optString("regime_label", "监测中"), 17, GOLD, true);
        reg.setPadding(0, dp(4), 0, dp(10));
        scoreCard.addView(reg);

        double macroRisk = snap.optDouble("macro_risk_score", 0);
        double geoRisk = snap.optDouble("geopolitical_risk_score", 0);
        scoreCard.addView(makeMeterRow("综合宏观风险评分", macroRisk, macroRisk >= 70 ? RED : AMBER));
        scoreCard.addView(makeMeterRow("地缘政治风险评分", geoRisk, geoRisk >= 65 ? RED : PURPLE));

        TextView exec = makeText(snap.optString("executive_summary", ""), 12, TEXT_MAIN, false);
        exec.setPadding(0, dp(10), 0, 0);
        scoreCard.addView(exec);
        contentContainer.addView(scoreCard);

        // 核心利率与市场指标 2x3 网格
        LinearLayout gridCard = makeCard();
        gridCard.addView(makeText("核心跨市场利率与汇率指标", 15, TEXT_MAIN, true));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(10), 0, dp(6));
        row1.addView(makeKpiCell("美债 10Y", String.format("%.2f%%", snap.optDouble("us_10y_yield", 0)),
                "Fed " + String.format("%.2f%%", snap.optDouble("fed_rate_upper", 0)), RED));
        row1.addView(makeKpiCell("中债 10Y", String.format("%.2f%%", snap.optDouble("cn_10y_yield", 0)),
                "1Y LPR " + String.format("%.2f%%", snap.optDouble("cn_lpr_1y", 0)), BLUE));
        row1.addView(makeKpiCell("中美利差", String.format("%.0fbp", snap.optDouble("cn_us_spread_bps", 0)),
                "10Y 倒挂", GOLD));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(4), 0, dp(2));
        row2.addView(makeKpiCell("现货黄金", "$" + moneyFmt.format(snap.optDouble("gold_usd_oz", 0)),
                "USD/oz", GOLD));
        row2.addView(makeKpiCell("欧/日利率", String.format("%.2f / %.2f",
                snap.optDouble("ecb_deposit_rate", 0), snap.optDouble("boj_policy_rate", 0)), "ECB / BOJ", PURPLE));
        row2.addView(makeKpiCell("USD/CNY", String.format("%.3f", snap.optDouble("usdcny_rate", 0)),
                "VIX " + String.format("%.1f", snap.optDouble("vix_index", 0)), GREEN));

        gridCard.addView(row1);
        gridCard.addView(row2);
        contentContainer.addView(gridCard);

        // 各国央行动态卡片
        JSONObject countries = snap.optJSONObject("country_metrics");
        if (countries != null) {
            Iterator<String> keys = countries.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject cObj = countries.optJSONObject(k);
                if (cObj == null) continue;
                LinearLayout cc = makeCard();
                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView cname = makeText(cObj.optString("name", k) + "  ·  " + cObj.optString("stance", ""), 14, TEXT_MAIN, true);
                cname.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                top.addView(cname);
                top.addView(makeBadge(cObj.optString("risk_level", ""), Color.parseColor("#24304A"), GOLD));
                cc.addView(top);

                TextView rate = makeText("政策利率：" + cObj.optString("policy_rate", "") + "   |   10Y/资产：" + cObj.optString("bond_10y", ""),
                        12, BLUE, false);
                rate.setPadding(0, dp(6), 0, dp(4));
                cc.addView(rate);
                cc.addView(makeText(cObj.optString("note", ""), 12, TEXT_MUTED, false));
                contentContainer.addView(cc);
            }
        }
    }

    private void renderEventsTab() {
        JSONArray events = bundle.events;
        if (events == null || events.length() == 0) {
            LinearLayout empty = makeCard();
            empty.addView(makeText("暂无地缘政治动态，点击右上角「刷新」从 Supabase 拉取。", 13, TEXT_MUTED, false));
            contentContainer.addView(empty);
            return;
        }
        for (int i = 0; i < events.length(); i++) {
            JSONObject ev = events.optJSONObject(i);
            if (ev == null) continue;
            String sev = ev.optString("severity", "MEDIUM");
            int sevCol = "HIGH".equals(sev) ? RED : ("MEDIUM".equals(sev) ? AMBER : GREEN);

            LinearLayout c = makeCard();
            LinearLayout tags = new LinearLayout(this);
            tags.setOrientation(LinearLayout.HORIZONTAL);
            tags.addView(makeBadge(sev, Color.parseColor("#2A1822"), sevCol));

            TextView reg = makeBadge(ev.optString("region", "") + " · " + ev.optString("category", ""),
                    Color.parseColor("#1D2A44"), BLUE);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.leftMargin = dp(6);
            reg.setLayoutParams(rlp);
            tags.addView(reg);
            c.addView(tags);

            TextView title = makeText(ev.optString("title", ""), 15, TEXT_MAIN, true);
            title.setPadding(0, dp(8), 0, dp(4));
            c.addView(title);

            c.addView(makeText(ev.optString("summary", ""), 12, TEXT_MUTED, false));

            LinearLayout impBox = new LinearLayout(this);
            impBox.setOrientation(LinearLayout.VERTICAL);
            impBox.setBackground(roundedBox(BG_SUBCARD, BORDER_COL, 8));
            impBox.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            impLp.topMargin = dp(8);
            impBox.setLayoutParams(impLp);
            impBox.addView(makeText("100万组合映射影响", 11, GOLD, true));
            impBox.addView(makeText(ev.optString("asset_implication", ""), 12, TEXT_MAIN, false));
            c.addView(impBox);

            contentContainer.addView(c);
        }
    }

    private void renderAlertsTab() {
        JSONArray alerts = bundle.alerts;
        if (alerts == null || alerts.length() == 0) {
            LinearLayout empty = makeCard();
            empty.addView(makeText("当前无活跃风险预警，组合运行处于安全边界内。", 13, GREEN, false));
            contentContainer.addView(empty);
            return;
        }
        for (int i = 0; i < alerts.length(); i++) {
            JSONObject al = alerts.optJSONObject(i);
            if (al == null) continue;
            String sev = al.optString("severity", "INFO");
            int sevCol = "CRITICAL".equals(sev) ? RED : ("WARN".equals(sev) ? AMBER : BLUE);

            LinearLayout c = makeCard();
            c.addView(makeBadge(sev + " · " + al.optString("alert_type", ""), Color.parseColor("#1F2937"), sevCol));

            TextView title = makeText(al.optString("title", ""), 15, TEXT_MAIN, true);
            title.setPadding(0, dp(8), 0, dp(4));
            c.addView(title);

            c.addView(makeText("触发条件：" + al.optString("trigger_condition", ""), 12, TEXT_MUTED, false));
            TextView act = makeText("建议动作：" + al.optString("recommended_action", ""), 13, GOLD, false);
            act.setPadding(0, dp(6), 0, 0);
            c.addView(act);
            contentContainer.addView(c);
        }
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBox(BG_CARD, BORDER_COL, 14));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout makeKpiCell(String label, String val, String sub, int valColor) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setBackground(roundedBox(BG_SUBCARD, BORDER_COL, 10));
        cell.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        cell.setLayoutParams(lp);

        cell.addView(makeText(label, 11, TEXT_MUTED, false));
        TextView vTv = makeText(val, 15, valColor, true);
        vTv.setPadding(0, dp(2), 0, dp(2));
        cell.addView(vTv);
        cell.addView(makeText(sub, 10, TEXT_MUTED, false));
        return cell;
    }

    private LinearLayout makeMeterRow(String label, double score, int barColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(4), 0, dp(6));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView l = makeText(label, 12, TEXT_MUTED, false);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = makeText(String.format("%.1f / 100", score), 12, barColor, true);
        top.addView(l);
        top.addView(v);
        box.addView(top);

        FrameLayout track = new FrameLayout(this);
        track.setBackground(roundedBox(Color.parseColor("#1E293B"), 0, 4));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        trLp.topMargin = dp(4);
        track.setLayoutParams(trLp);

        LinearLayout fillWrap = new LinearLayout(this);
        fillWrap.setOrientation(LinearLayout.HORIZONTAL);
        fillWrap.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        float pct = (float) Math.max(0.0, Math.min(100.0, score));
        View fill = new View(this);
        fill.setBackground(roundedBox(barColor, 0, 4));
        fill.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct));
        View rest = new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100f - pct));
        fillWrap.addView(fill);
        fillWrap.addView(rest);
        track.addView(fillWrap);
        box.addView(track);
        return box;
    }

    private TextView makeBadge(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(8), dp(3), dp(8), dp(3));
        tv.setBackground(roundedBox(bg, 0, 8));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private TextView makeText(String text, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) {
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return tv;
    }
}
