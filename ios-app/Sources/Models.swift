import Foundation

struct CountryMetric: Codable, Identifiable {
    var id: String { name }
    let name: String
    let policy_rate: String
    let bond_10y: String
    let stance: String
    let risk_level: String
    let note: String
}

struct MacroSnapshot: Codable {
    let snapshot_date: String
    let regime: String?
    let regime_label: String
    let macro_risk_score: Double
    let geopolitical_risk_score: Double
    let fed_rate_upper: Double?
    let us_10y_yield: Double?
    let cn_10y_yield: Double?
    let cn_lpr_1y: Double?
    let ecb_deposit_rate: Double?
    let boj_policy_rate: Double?
    let usdcny_rate: Double?
    let gold_usd_oz: Double?
    let dxy_index: Double?
    let vix_index: Double?
    let cn_us_spread_bps: Double?
    let country_metrics: [String: CountryMetric]?
    let executive_summary: String
}

struct AllocationItem: Codable, Identifiable {
    var id: String { bucket ?? asset_name }
    let bucket: String?
    let asset_name: String
    let etf_examples: String
    let weight_pct: Double
    let amount_cny: Double
    let expected_yield_pct: Double
    let max_dd_contrib_pct: Double?
    let liquidity: String
    let role: String
    let action_note: String
}

struct AllocationPlan: Codable {
    let plan_date: String
    let capital_cny: Double
    let risk_profile_label: String
    let expected_annual_return_low: Double
    let expected_annual_return_high: Double
    let expected_annual_return_mid: Double
    let estimated_max_drawdown: Double
    let liquidity_t1_ratio: Double
    let sharpe_estimate: Double?
    let allocations: [AllocationItem]
    let execution_rules: [String]
    let rationale: String
}

struct GeoEvent: Codable, Identifiable {
    var id: String { event_key }
    let event_key: String
    let published_at: String?
    let region: String
    let category: String
    let severity: String
    let impact_direction: String
    let title: String
    let summary: String
    let asset_implication: String
    let source_name: String?
}

struct RebalanceAlert: Codable, Identifiable {
    var id: String { "\(alert_type)-\(title)" }
    let alert_type: String
    let severity: String
    let title: String
    let trigger_condition: String
    let recommended_action: String
    let status: String
}

struct DashboardCachePayload: Codable {
    let snapshot: MacroSnapshot
    let plan: AllocationPlan
    let events: [GeoEvent]
    let alerts: [RebalanceAlert]
    let syncedAt: String
}
