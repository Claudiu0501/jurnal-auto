package dk.jurnalauto.domain

object ReportMath {
    fun amountFor(distanceMeters: Double, ratePerKm: Double): Double {
        return Geo.metersToKm(distanceMeters) * ratePerKm
    }

    fun totals(rows: List<ReportTripRow>, ratePerKm: Double): ReportTotals {
        var business = 0.0
        var private = 0.0
        var unclassified = 0.0
        rows.forEach { row ->
            when (row.classification) {
                TripClassification.BUSINESS -> business += row.distanceMeters
                TripClassification.PRIVATE -> private += row.distanceMeters
                TripClassification.UNCLASSIFIED -> unclassified += row.distanceMeters
            }
        }
        val total = business + private + unclassified
        return ReportTotals(
            tripCount = rows.size,
            businessMeters = business,
            privateMeters = private,
            unclassifiedMeters = unclassified,
            totalMeters = total,
            businessAmount = amountFor(business, ratePerKm),
            privateAmount = amountFor(private, ratePerKm),
            totalAmount = amountFor(total, ratePerKm),
        )
    }

    fun filterRows(
        rows: List<ReportTripRow>,
        fromMsInclusive: Long,
        toMsInclusive: Long,
        businessOnly: Boolean,
    ): List<ReportTripRow> {
        return rows.filter { row ->
            row.startedAtMs in fromMsInclusive..toMsInclusive &&
                (!businessOnly || row.classification == TripClassification.BUSINESS)
        }.sortedBy { it.startedAtMs }
    }
}
