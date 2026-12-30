import Foundation
import SwiftUI

@MainActor
final class SupabaseService: ObservableObject {
    static let defaultURL = "https://izfqqdjrglsqxoikoqqy.supabase.co"
    static let defaultPublishableKey = "sb_publishable__41nf1lc09obB7v2Vm00lg_qGGvsYKw"

    private let cacheKey = "macro_wealth_ios_cache_v1"
    private let urlKey = "macro_wealth_supabase_url"
    private let apiKeyStorageKey = "macro_wealth_supabase_key"

    @Published var supabaseURL: String
    @Published var apiKey: String
    @Published var snapshot: MacroSnapshot
    @Published var plan: AllocationPlan
    @Published var events: [GeoEvent]
    @Published var alerts: [RebalanceAlert]
    @Published var syncedAt: String
    @Published var isLoading = false
    @Published var errorMessage: String?

    init() {
        let defaults = UserDefaults.standard
        self.supabaseURL = defaults.string(forKey: urlKey) ?? Self.defaultURL
        self.apiKey = defaults.string(forKey: apiKeyStorageKey) ?? Self.defaultPublishableKey

        if let data = defaults.data(forKey: cacheKey),
           let cached = try? JSONDecoder().decode(DashboardCachePayload.self, from: data) {
            self.snapshot = cached.snapshot
            self.plan = cached.plan
            self.events = cached.events
            self.alerts = cached.alerts
            self.syncedAt = "本地缓存 · \(cached.syncedAt)"
        } else {
            let fb = Self.offlineFallback()
            self.snapshot = fb.snapshot
            self.plan = fb.plan
            self.events = fb.events
            self.alerts = fb.alerts
            self.syncedAt = fb.syncedAt
        }
    }

    func saveConfig(url: String, key: String) {
        let cleanURL = url.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanKey = key.trimmingCharacters(in: .whitespacesAndNewlines)
        supabaseURL = cleanURL.isEmpty ? Self.defaultURL : cleanURL
        apiKey = cleanKey.isEmpty ? Self.defaultPublishableKey : cleanKey
        UserDefaults.standard.set(supabaseURL, forKey: urlKey)
        UserDefaults.standard.set(apiKey, forKey: apiKeyStorageKey)
    }

    func refresh() async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            async let snapsTask: [MacroSnapshot] = fetch(path: "wealth_macro_snapshots?select=*&order=snapshot_date.desc,created_at.desc&limit=1")
            async let plansTask: [AllocationPlan] = fetch(path: "wealth_allocation_plans?select=*&is_latest=eq.true&order=created_at.desc&limit=1")
            async let eventsTask: [GeoEvent] = fetch(path: "wealth_geopolitical_events?select=*&order=published_at.desc&limit=15")
            async let alertsTask: [RebalanceAlert] = fetch(path: "wealth_rebalance_alerts?select=*&status=eq.OPEN&order=created_at.desc&limit=12")

            let (snaps, plans, evs, als) = try await (snapsTask, plansTask, eventsTask, alertsTask)
            if let s = snaps.first { self.snapshot = s }
            if let p = plans.first { self.plan = p }
            self.events = evs
            self.alerts = als

            let df = DateFormatter()
            df.dateFormat = "MM-dd HH:mm"
            let ts = df.string(from: Date())
            self.syncedAt = "Supabase 已同步 · \(ts)"

            let payload = DashboardCachePayload(
                snapshot: self.snapshot,
                plan: self.plan,
                events: self.events,
                alerts: self.alerts,
                syncedAt: ts
            )
            if let encoded = try? JSONEncoder().encode(payload) {
                UserDefaults.standard.set(encoded, forKey: cacheKey)
            }
        } catch {
            self.errorMessage = "同步失败，展示缓存数据：\(error.localizedDescription)"
        }
    }

    private func fetch<T: Decodable>(path: String) async throws -> T {
        let base = supabaseURL.hasSuffix("/") ? String(supabaseURL.dropLast()) : supabaseURL
        guard let url = URL(string: "\(base)/rest/v1/\(path)") else {
            throw URLError(.badURL)
        }
        var req = URLRequest(url: url, timeoutInterval: 12)
        req.httpMethod = "GET"
        req.setValue(apiKey, forHTTPHeaderField: "apikey")
        req.setValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json", forHTTPHeaderField: "Accept")

        let (data, resp) = try await URLSession.shared.data(for: req)
        guard let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            let code = (resp as? HTTPURLResponse)?.statusCode ?? -1
            throw NSError(domain: "SupabaseService", code: code, userInfo: [NSLocalizedDescriptionKey: "HTTP \(code)"])
        }
        return try JSONDecoder().decode(T.self, from: data)
    }

    static func offlineFallback() -> DashboardCachePayload {
        let snap = MacroSnapshot(
            snapshot_date: "2026-12-30",
            regime: "GLOBAL_TIGHTENING_CN_LOW_RATE",
            regime_label: "全球紧缩分化·国内低息防波期",
            macro_risk_score: 66.76,
            geopolitical_risk_score: 68.92,
            fed_rate_upper: 4.25,
            us_10y_yield: 5.05,
            cn_10y_yield: 1.53,
            cn_lpr_1y: 3.00,
            ecb_deposit_rate: 2.75,
            boj_policy_rate: 1.50,
            usdcny_rate: 7.2850,
            gold_usd_oz: 3540.0,
            dxy_index: 107.8,
            vix_index: 17.6,
            cn_us_spread_bps: -352.0,
            country_metrics: [
                "US": CountryMetric(name: "美国", policy_rate: "4.00%-4.25%", bond_10y: "5.05%", stance: "偏鹰紧缩", risk_level: "高利率压力", note: "美债站上5%，美元短债票息极具吸引力。"),
                "CN": CountryMetric(name: "中国", policy_rate: "LPR 1Y 3.00%", bond_10y: "1.53%", stance: "稳健偏松·防长债过热", risk_level: "低息久期拥挤", note: "严禁低位重仓超长国债，短债+红利为主。"),
                "EU": CountryMetric(name: "欧元区", policy_rate: "存款利率 2.75%", bond_10y: "2.75%-3.10%", stance: "防御性紧缩", risk_level: "能源通胀敏感", note: "能源成本传导引发小幅加息。"),
                "JP": CountryMetric(name: "日本", policy_rate: "1.50%", bond_10y: "1.65%-1.85%", stance: "货币正常化加息", risk_level: "套息平仓扰动", note: "利率创1995年以来新高，警惕全球流动性抽血。")
            ],
            executive_summary: "美债10Y升至5.05%而中债10Y仅1.53%（中美利差-352bps）。100万防守保本策略严控国内债久期，借道QDII美元短债捕获5%+跨境利差，并搭配红利低波与黄金ETF防波。"
        )
        let plan = AllocationPlan(
            plan_date: "2026-12-30",
            capital_cny: 1_000_000,
            risk_profile_label: "防守保本型（年化3.5%-5.5%，回撤≤3%）",
            expected_annual_return_low: 3.13,
            expected_annual_return_high: 5.03,
            expected_annual_return_mid: 3.98,
            estimated_max_drawdown: 1.81,
            liquidity_t1_ratio: 55.0,
            sharpe_estimate: 1.79,
            allocations: [
                AllocationItem(bucket: "CASH_MMF", asset_name: "现金与货币流动性池", etf_examples: "银华日利(511880) / 头部货币基金", weight_pct: 16, amount_cny: 160000, expected_yield_pct: 1.65, max_dd_contrib_pct: 0.01, liquidity: "T+0/T+1", role: "应急备用金+补仓干粉", action_note: "一次性配齐，随时可取。"),
                AllocationItem(bucket: "NCD_SHORT_BOND", asset_name: "同业存单与超短债底仓", etf_examples: "同业存单AAA指数 / 短融ETF(511360)", weight_pct: 27, amount_cny: 270000, expected_yield_pct: 2.35, max_dd_contrib_pct: 0.09, liquidity: "T+1", role: "零信用下沉压舱石", action_note: "主配AAA级存单与超短债。"),
                AllocationItem(bucket: "CN_SHORT_MID_BOND", asset_name: "中短久期利率与政金债", etf_examples: "政金债券ETF(511520) / 国债ETF(511010)", weight_pct: 12, amount_cny: 120000, expected_yield_pct: 2.68, max_dd_contrib_pct: 0.17, liquidity: "T+0/T+1", role: "国内防御票息（久期≤3.5年）", action_note: "严禁重仓30年超长国债ETF。"),
                AllocationItem(bucket: "QDII_USD_SHORT_BOND", asset_name: "QDII美元短债/海外高息固收", etf_examples: "场外公募QDII美元短债人民币份额", weight_pct: 26, amount_cny: 260000, expected_yield_pct: 5.50, max_dd_contrib_pct: 0.68, liquidity: "T+2~T+3", role: "核心高息引擎（吃中美利差）", action_note: "场外按周定投化解限购，禁买高溢价场内QDII。"),
                AllocationItem(bucket: "CN_DIVIDEND_LOW_VOL", asset_name: "A股高股息红利低波ETF", etf_examples: "红利低波ETF(512890) / 央企红利(560700)", weight_pct: 10, amount_cny: 100000, expected_yield_pct: 7.20, max_dd_contrib_pct: 1.15, liquidity: "T+1", role: "高股息收益增强", action_note: "分3批逢回踩建仓，权重上限12%。"),
                AllocationItem(bucket: "CN_GOLD_ETF", asset_name: "国内黄金ETF（地缘对冲）", etf_examples: "黄金ETF(518880) / 易方达黄金(159934)", weight_pct: 9, amount_cny: 90000, expected_yield_pct: 6.80, max_dd_contrib_pct: 0.94, liquidity: "T+0", role: "地缘冲突与汇率防弹衣", action_note: "回调至$3,540/oz分3批建仓，上限10%。")
            ],
            execution_rules: [
                "3-3-4分批建仓，QDII美元短债按日/周定投化解限购",
                "组合浮亏-2.0%预警、-2.6%压降红利+黄金至10%以下",
                "每季度末或偏离目标权重±3%执行再平衡"
            ],
            rationale: "81%固收与流动性安全垫筑底（T+1流动性55%），26%国内合规QDII美元短债捕获中美352bp利差，10%红利低波+9%黄金ETF增强收益与对冲尾部风险。"
        )
        return DashboardCachePayload(snapshot: snap, plan: plan, events: [], alerts: [], syncedAt: "离线内置快照 (2026-12-30)")
    }
}
