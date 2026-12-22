package dk.jurnalauto.domain

data class ReportLabels(
    val language: String,
    val title: String,
    val company: String,
    val cvr: String,
    val driver: String,
    val plate: String,
    val period: String,
    val rate: String,
    val businessKm: String,
    val privateKm: String,
    val totalKm: String,
    val reimbursement: String,
    val colDate: String,
    val colFrom: String,
    val colTo: String,
    val colPurpose: String,
    val colType: String,
    val colKm: String,
    val colAmount: String,
    val totalRow: String,
    val businessType: String,
    val privateType: String,
    val unclassifiedType: String,
    val currencySuffix: String,
    val rateUnit: String,
) {
    fun typeLabel(classification: TripClassification): String = when (classification) {
        TripClassification.BUSINESS -> businessType
        TripClassification.PRIVATE -> privateType
        TripClassification.UNCLASSIFIED -> unclassifiedType
    }

    companion object {
        fun forLanguage(language: String): ReportLabels = when (language) {
            "ro" -> Romanian
            "en" -> English
            else -> Danish
        }

        val Danish = ReportLabels(
            language = "da",
            title = "Kørebog",
            company = "Virksomhed",
            cvr = "CVR-nr.",
            driver = "Chauffør",
            plate = "Registreringsnummer",
            period = "Periode",
            rate = "Sats",
            businessKm = "Erhvervskørsel",
            privateKm = "Privat kørsel",
            totalKm = "Samlet afstand",
            reimbursement = "Kørselsgodtgørelse",
            colDate = "Dato",
            colFrom = "Fra",
            colTo = "Til",
            colPurpose = "Formål / Note",
            colType = "Type",
            colKm = "Km",
            colAmount = "Beløb (kr.)",
            totalRow = "I alt",
            businessType = "Erhverv",
            privateType = "Privat",
            unclassifiedType = "Uklassificeret",
            currencySuffix = "kr.",
            rateUnit = "kr./km",
        )

        val Romanian = ReportLabels(
            language = "ro",
            title = "Jurnal de bord",
            company = "Firmă",
            cvr = "CVR",
            driver = "Șofer",
            plate = "Nr. înmatriculare",
            period = "Perioadă",
            rate = "Tarif",
            businessKm = "Km muncă",
            privateKm = "Km privat",
            totalKm = "Km total",
            reimbursement = "Decont",
            colDate = "Dată",
            colFrom = "De la",
            colTo = "La",
            colPurpose = "Scop / Notă",
            colType = "Tip",
            colKm = "Km",
            colAmount = "Sumă (kr.)",
            totalRow = "Total",
            businessType = "Muncă",
            privateType = "Privat",
            unclassifiedType = "Neclasificat",
            currencySuffix = "kr.",
            rateUnit = "kr./km",
        )

        val English = ReportLabels(
            language = "en",
            title = "Mileage log",
            company = "Company",
            cvr = "CVR no.",
            driver = "Driver",
            plate = "Registration number",
            period = "Period",
            rate = "Rate",
            businessKm = "Business mileage",
            privateKm = "Private mileage",
            totalKm = "Total distance",
            reimbursement = "Mileage allowance",
            colDate = "Date",
            colFrom = "From",
            colTo = "To",
            colPurpose = "Purpose / Note",
            colType = "Type",
            colKm = "Km",
            colAmount = "Amount (kr.)",
            totalRow = "Total",
            businessType = "Business",
            privateType = "Private",
            unclassifiedType = "Unclassified",
            currencySuffix = "kr.",
            rateUnit = "kr./km",
        )
    }
}
