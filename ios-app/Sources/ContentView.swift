import SwiftUI
import Charts

private let bgDark = Color(red: 0.043, green: 0.063, blue: 0.106)
private let bgCard = Color(red: 0.075, green: 0.110, blue: 0.180)
private let bgSub = Color(red: 0.098, green: 0.141, blue: 0.231)
private let goldAccent = Color(red: 0.961, green: 0.725, blue: 0.259)
private let greenAccent = Color(red: 0.063, green: 0.725, blue: 0.506)
private let blueAccent = Color(red: 0.220, green: 0.741, blue: 0.973)
private let redAccent = Color(red: 0.937, green: 0.267, blue: 0.267)
private let amberAccent = Color(red: 0.961, green: 0.620, blue: 0.043)

private let slicePalette: [Color] = [
    blueAccent,
    greenAccent,
    Color(red: 0.388, green: 0.400, blue: 0.945),
    goldAccent,
    Color(red: 0.957, green: 0.247, blue: 0.369),
    Color(red: 0.918, green: 0.702, blue: 0.031)
]

struct ContentView: View {
    @StateObject private var service = SupabaseService()
    @State private var showSettings = false

    var body: some View {
        TabView {
            PortfolioTabView(service: service, showSettings: $showSettings)
                .tabItem { Label("100万配置", systemImage: "chart.pie.fill") }

            MacroTabView(service: service, showSettings: $showSettings)
                .tabItem { Label("全球宏观", systemImage: "globe.asia.australia.fill") }

            EventsTabView(service: service, showSettings: $showSettings)
                .tabItem { Label("政治动态", systemImage: "newspaper.fill") }

            AlertsTabView(service: service, showSettings: $showSettings)
                .tabItem { Label("风控预警", systemImage: "exclamationmark.shield.fill") }
        }
        .tint(goldAccent)
        .task {
            await service.refresh()
        }
        .sheet(isPresented: $showSettings) {
            SettingsSheet(service: service)
        }
    }
}

struct TopBarStatus: View {
    @ObservedObject var service: SupabaseService
    @Binding var showSettings: Bool

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("宏观理财雷达")
                    .font(.headline.bold())
                    .foregroundStyle(.white)
                Text(service.syncedAt)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Button {
                showSettings = true
            } label: {
                Image(systemName: "gearshape")
                    .padding(8)
                    .background(bgSub)
                    .clipShape(Circle())
            }
            Button {
                Task { await service.refresh() }
            } label: {
                if service.isLoading {
                    ProgressView().tint(goldAccent).padding(6)
                } else {
                    Image(systemName: "arrow.clockwise")
                        .padding(8)
                        .background(bgSub)
                        .clipShape(Circle())
                }
            }
        }
    }
}

struct PortfolioTabView: View {
    @ObservedObject var service: SupabaseService
    @Binding var showSettings: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                TopBarStatus(service: service, showSettings: $showSettings)

                if let err = service.errorMessage {
                    Text(err)
                        .font(.caption)
                        .foregroundStyle(amberAccent)
                        .padding(10)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(bgCard)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }

                // 顶部总览卡
                VStack(alignment: .leading, spacing: 10) {
                    Text(service.snapshot.regime_label)
                        .font(.caption.bold())
                        .foregroundStyle(goldAccent)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(bgSub)
                        .clipShape(Capsule())

                    Text("¥ \(Int(service.plan.capital_cny).formatted())")
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .foregroundStyle(.white)

                    Text(service.plan.risk_profile_label)
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    HStack(spacing: 8) {
                        KpiTile(title: "预期年化", value: String(format: "%.2f%%", service.plan.expected_annual_return_mid), sub: String(format: "%.1f%%~%.1f%%", service.plan.expected_annual_return_low, service.plan.expected_annual_return_high), color: goldAccent)
                        KpiTile(title: "预估最大回撤", value: String(format: "%.2f%%", service.plan.estimated_max_drawdown), sub: "约束 ≤ 3.0%", color: greenAccent)
                        KpiTile(title: "T+1 流动性", value: String(format: "%.0f%%", service.plan.liquidity_t1_ratio), sub: "随时可动用", color: blueAccent)
                    }
                }
                .padding(16)
                .background(bgCard)
                .clipShape(RoundedRectangle(cornerRadius: 16))

                // 原生 Swift Charts 环形资产图
                VStack(alignment: .leading, spacing: 12) {
                    Text("资产配置结构（全国内合规渠道）")
                        .font(.subheadline.bold())
                        .foregroundStyle(.white)

                    HStack(spacing: 14) {
                        Chart(Array(service.plan.allocations.enumerated()), id: \.offset) { idx, item in
                            SectorMark(
                                angle: .value("权重", item.weight_pct),
                                innerRadius: .ratio(0.62),
                                angularInset: 1.5
                            )
                            .foregroundStyle(slicePalette[idx % slicePalette.count])
                        }
                        .frame(width: 132, height: 132)

                        VStack(alignment: .leading, spacing: 6) {
                            ForEach(Array(service.plan.allocations.enumerated()), id: \.offset) { idx, item in
                                HStack(spacing: 6) {
                                    Circle()
                                        .fill(slicePalette[idx % slicePalette.count])
                                        .frame(width: 8, height: 8)
                                    Text(item.asset_name)
                                        .font(.caption2)
                                        .foregroundStyle(.white)
                                        .lineLimit(1)
                                    Spacer()
                                    Text(String(format: "%.0f%%", item.weight_pct))
                                        .font(.caption2.bold())
                                        .foregroundStyle(slicePalette[idx % slicePalette.count])
                                }
                            }
                        }
                    }
                }
                .padding(16)
                .background(bgCard)
                .clipShape(RoundedRectangle(cornerRadius: 16))

                // 每类资产明细卡片
                ForEach(Array(service.plan.allocations.enumerated()), id: \.offset) { idx, item in
                    let accent = slicePalette[idx % slicePalette.count]
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(item.asset_name)
                                .font(.subheadline.bold())
                                .foregroundStyle(.white)
                            Spacer()
                            Text("¥ \(Int(item.amount_cny).formatted())")
                                .font(.subheadline.bold())
                                .foregroundStyle(accent)
                        }
                        Text(String(format: "权重 %.1f%% · 预期年化 %.2f%% · 流动性 %@", item.weight_pct, item.expected_yield_pct, item.liquidity))
                            .font(.caption)
                            .foregroundStyle(accent)
                        Text("参考标的：\(item.etf_examples)")
                            .font(.caption)
                            .foregroundStyle(.white.opacity(0.92))
                        Text("执行策略：\(item.action_note)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(bgCard)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }

                // 执行纪律
                VStack(alignment: .leading, spacing: 8) {
                    Text("配置论证与风控纪律")
                        .font(.subheadline.bold())
                        .foregroundStyle(goldAccent)
                    Text(service.plan.rationale)
                        .font(.caption)
                        .foregroundStyle(.white.opacity(0.92))
                    ForEach(service.plan.execution_rules, id: \.self) { rule in
                        Text("• \(rule)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(bgCard)
                .clipShape(RoundedRectangle(cornerRadius: 14))
            }
            .padding()
        }
        .background(bgDark.ignoresSafeArea())
        .refreshable { await service.refresh() }
    }
}

struct MacroTabView: View {
    @ObservedObject var service: SupabaseService
    @Binding var showSettings: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                TopBarStatus(service: service, showSettings: $showSettings)

                VStack(alignment: .leading, spacing: 10) {
                    Text("全球宏观周期 · \(service.snapshot.snapshot_date)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(service.snapshot.regime_label)
                        .font(.title3.bold())
                        .foregroundStyle(goldAccent)

                    RiskMeter(title: "综合宏观风险评分", score: service.snapshot.macro_risk_score, color: amberAccent)
                    RiskMeter(title: "地缘政治风险评分", score: service.snapshot.geopolitical_risk_score, color: redAccent)

                    Text(service.snapshot.executive_summary)
                        .font(.caption)
                        .foregroundStyle(.white.opacity(0.92))
                        .padding(.top, 4)
                }
                .padding(16)
                .background(bgCard)
                .clipShape(RoundedRectangle(cornerRadius: 16))

                VStack(alignment: .leading, spacing: 10) {
                    Text("核心跨市场利率与汇率")
                        .font(.subheadline.bold())
                        .foregroundStyle(.white)
                    HStack(spacing: 8) {
                        KpiTile(title: "美债 10Y", value: String(format: "%.2f%%", service.snapshot.us_10y_yield ?? 0), sub: String(format: "Fed %.2f%%", service.snapshot.fed_rate_upper ?? 0), color: redAccent)
                        KpiTile(title: "中债 10Y", value: String(format: "%.2f%%", service.snapshot.cn_10y_yield ?? 0), sub: String(format: "LPR %.2f%%", service.snapshot.cn_lpr_1y ?? 0), color: blueAccent)
                        KpiTile(title: "中美利差", value: String(format: "%.0fbp", service.snapshot.cn_us_spread_bps ?? 0), sub: "10Y 倒挂", color: goldAccent)
                    }
                    HStack(spacing: 8) {
                        KpiTile(title: "现货黄金", value: "$\(Int(service.snapshot.gold_usd_oz ?? 0).formatted())", sub: "USD/oz", color: goldAccent)
                        KpiTile(title: "欧 / 日利率", value: String(format: "%.2f/%.2f", service.snapshot.ecb_deposit_rate ?? 0, service.snapshot.boj_policy_rate ?? 0), sub: "ECB / BOJ", color: .purple)
                        KpiTile(title: "USD/CNY", value: String(format: "%.3f", service.snapshot.usdcny_rate ?? 0), sub: String(format: "VIX %.1f", service.snapshot.vix_index ?? 0), color: greenAccent)
                    }
                }
                .padding(16)
                .background(bgCard)
                .clipShape(RoundedRectangle(cornerRadius: 16))

                if let countries = service.snapshot.country_metrics {
                    let order = ["US", "CN", "EU", "JP", "GLOBAL_FX_GOLD"]
                    ForEach(order, id: \.self) { key in
                        if let c = countries[key] {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text("\(c.name) · \(c.stance)")
                                        .font(.subheadline.bold())
                                        .foregroundStyle(.white)
                                    Spacer()
                                    Text(c.risk_level)
                                        .font(.caption2.bold())
                                        .foregroundStyle(goldAccent)
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 3)
                                        .background(bgSub)
                                        .clipShape(Capsule())
                                }
                                Text("利率：\(c.policy_rate)  |  10Y/资产：\(c.bond_10y)")
                                    .font(.caption)
                                    .foregroundStyle(blueAccent)
                                Text(c.note)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .padding(14)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(bgCard)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                        }
                    }
                }
            }
            .padding()
        }
        .background(bgDark.ignoresSafeArea())
        .refreshable { await service.refresh() }
    }
}

struct EventsTabView: View {
    @ObservedObject var service: SupabaseService
    @Binding var showSettings: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                TopBarStatus(service: service, showSettings: $showSettings)

                if service.events.isEmpty {
                    Text("下拉刷新以同步 Supabase 全球金融政治动态。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(bgCard)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }

                ForEach(service.events) { ev in
                    let sevColor: Color = ev.severity == "HIGH" ? redAccent : (ev.severity == "MEDIUM" ? amberAccent : greenAccent)
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 6) {
                            Text(ev.severity)
                                .font(.caption2.bold())
                                .foregroundStyle(sevColor)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(sevColor.opacity(0.16))
                                .clipShape(Capsule())
                            Text("\(ev.region) · \(ev.category)")
                                .font(.caption2)
                                .foregroundStyle(blueAccent)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(bgSub)
                                .clipShape(Capsule())
                        }
                        Text(ev.title)
                            .font(.subheadline.bold())
                            .foregroundStyle(.white)
                        Text(ev.summary)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        VStack(alignment: .leading, spacing: 4) {
                            Text("100万组合映射影响")
                                .font(.caption2.bold())
                                .foregroundStyle(goldAccent)
                            Text(ev.asset_implication)
                                .font(.caption)
                                .foregroundStyle(.white.opacity(0.92))
                        }
                        .padding(10)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(bgSub)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(bgCard)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding()
        }
        .background(bgDark.ignoresSafeArea())
        .refreshable { await service.refresh() }
    }
}

struct AlertsTabView: View {
    @ObservedObject var service: SupabaseService
    @Binding var showSettings: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                TopBarStatus(service: service, showSettings: $showSettings)

                if service.alerts.isEmpty {
                    Text("当前无活跃风险预警，组合运行处于防守安全区内。")
                        .font(.caption)
                        .foregroundStyle(greenAccent)
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(bgCard)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }

                ForEach(service.alerts) { al in
                    let col: Color = al.severity == "CRITICAL" ? redAccent : (al.severity == "WARN" ? amberAccent : blueAccent)
                    VStack(alignment: .leading, spacing: 6) {
                        Text("\(al.severity) · \(al.alert_type)")
                            .font(.caption2.bold())
                            .foregroundStyle(col)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(col.opacity(0.16))
                            .clipShape(Capsule())
                        Text(al.title)
                            .font(.subheadline.bold())
                            .foregroundStyle(.white)
                        Text("触发条件：\(al.trigger_condition)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Text("建议动作：\(al.recommended_action)")
                            .font(.caption)
                            .foregroundStyle(goldAccent)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(bgCard)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding()
        }
        .background(bgDark.ignoresSafeArea())
        .refreshable { await service.refresh() }
    }
}

struct KpiTile: View {
    let title: String
    let value: String
    let sub: String
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title).font(.caption2).foregroundStyle(.secondary)
            Text(value).font(.subheadline.bold()).foregroundStyle(color).lineLimit(1).minimumScaleFactor(0.75)
            Text(sub).font(.system(size: 10)).foregroundStyle(.secondary).lineLimit(1)
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(bgSub)
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}

struct RiskMeter: View {
    let title: String
    let score: Double
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(title).font(.caption).foregroundStyle(.secondary)
                Spacer()
                Text(String(format: "%.1f / 100", score)).font(.caption.bold()).foregroundStyle(color)
            }
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4).fill(bgSub)
                    RoundedRectangle(cornerRadius: 4)
                        .fill(color)
                        .frame(width: geo.size.width * CGFloat(min(100, max(0, score)) / 100.0))
                }
            }
            .frame(height: 8)
        }
    }
}

struct SettingsSheet: View {
    @ObservedObject var service: SupabaseService
    @Environment(\.dismiss) private var dismiss
    @State private var urlText = ""
    @State private var keyText = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Supabase 只读数据源配置") {
                    TextField("Supabase URL", text: $urlText)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    TextField("Publishable / Anon Key", text: $keyText)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                }
                Section {
                    Button("恢复默认项目") {
                        urlText = SupabaseService.defaultURL
                        keyText = SupabaseService.defaultPublishableKey
                    }
                }
            }
            .navigationTitle("数据源设置")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存并同步") {
                        service.saveConfig(url: urlText, key: keyText)
                        Task { await service.refresh() }
                        dismiss()
                    }
                }
            }
            .onAppear {
                urlText = service.supabaseURL
                keyText = service.apiKey
            }
        }
    }
}
