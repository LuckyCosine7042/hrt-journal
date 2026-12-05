// SPDX-License-Identifier: GPL-3.0-only
import Foundation

/// Peak-normalized, first-order single-dose model. Timing inputs do not set an absolute concentration.
struct TimingCurve {
    let peakHours: Double
    let endHours: Double
    private let elimination: Double
    private let absorption: Double
    private let peak: Double

    init?(halfLifeHours: Double?, peakHours: Double?) {
        guard let halfLifeHours, let peakHours,
              halfLifeHours.isFinite, peakHours.isFinite,
              halfLifeHours > 0, halfLifeHours <= 1251,
              peakHours > 0 else { return nil }
        let elimination = log(2.0) / halfLifeHours
        let target = elimination * peakHours
        guard target > 0, target < 1 else { return nil }
        var lower = 0.0
        var upper = 1.0
        while log1p(upper) / upper > target, upper < 1e9 { upper *= 2 }
        guard log1p(upper) / upper <= target else { return nil }
        for _ in 0..<50 {
            let middle = (lower + upper) / 2
            if log1p(middle) / middle > target { lower = middle } else { upper = middle }
        }
        let absorption = elimination * (1 + (lower + upper) / 2)
        let peak = Self.value(peakHours, elimination: elimination, absorption: absorption)
        guard peak.isFinite, peak > 0 else { return nil }
        self.elimination = elimination
        self.absorption = absorption
        self.peak = peak
        self.peakHours = peakHours
        self.endHours = halfLifeHours * 7
    }

    func relativeLevel(at hours: Double) -> Double {
        guard hours > 0 else { return 0 }
        return Self.value(hours, elimination: elimination, absorption: absorption) / peak
    }

    private static func value(_ t: Double, elimination: Double, absorption: Double) -> Double {
        let difference = absorption - elimination
        if difference == 0 { return t * exp(-elimination * t) }
        return exp(-elimination * t) * -expm1(-difference * t) / difference
    }
}
