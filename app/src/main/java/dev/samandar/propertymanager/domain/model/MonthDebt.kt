package dev.samandar.propertymanager.domain.model

import java.util.Calendar

/** Qarzi bor bitta oy (jarimasiz). */
data class MonthDebt(
    val year: Int,
    val month: Int,
    val price: Double,
    val paid: Double,
) {
    val debt: Double get() = (price - paid).coerceAtLeast(0.0)
}

/**
 * Shartnomaning qarzdor oylari.
 * Faol shartnoma: joylashgan oydan joriy oygacha.
 * Tugagan shartnoma: to'lov kuni chiqib ketgan kundan OLDIN bo'lgan oylar
 * (birinchi oy har doim hisoblanadi).
 */
fun monthDebts(
    contract: ContractDomain,
    payments: List<PaymentDomain>,
    now: Long,
): List<MonthDebt> {
    fun calendar(millis: Long) = Calendar.getInstance().apply { timeInMillis = millis }
    fun monthIndex(c: Calendar) = c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)

    val start = calendar(contract.checkInDate)
    val first = monthIndex(start)
    val end = contract.endDate
        ?.takeIf { contract.status == ContractStatus.FINISHED }
        ?.let { calendar(it) }

    val last = if (end == null) {
        maxOf(first, monthIndex(calendar(now)))
    } else {
        val endMonth = monthIndex(end)
        val monthLength = end.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dueDay = minOf(start.get(Calendar.DAY_OF_MONTH), monthLength)
        val lastCharged = if (dueDay < end.get(Calendar.DAY_OF_MONTH)) endMonth else endMonth - 1
        maxOf(first, lastCharged)
    }

    return (first..last).map { index ->
        val year = index / 12
        val month = index % 12 + 1
        MonthDebt(
            year = year,
            month = month,
            price = contract.priceFor(year, month),
            paid = payments.filter { it.year == year && it.month == month }.sumOf { it.amount },
        )
    }.filter { it.debt > 0.0 }
}
