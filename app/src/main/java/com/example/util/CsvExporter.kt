package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.OrderRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CsvExporter {
    fun buildOrdersCsv(orders: List<OrderRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("Order ID,Customer Name,Mobile,Address,City,PinCode,Items,Total,Status,Date")
        for (order in orders) {
            val code = escapeCsv(order.orderCode.ifBlank { order.id })
            val name = escapeCsv(order.customer.name)
            val phone = escapeCsv(order.customer.phone)
            val house = escapeCsv(order.customer.house)
            val city = escapeCsv(order.customer.city)
            val pincode = escapeCsv(order.customer.pincode)
            val items = escapeCsv(order.items)
            val status = escapeCsv(order.status)
            val date = escapeCsv(order.date)
            sb.appendLine("$code,$name,$phone,$house,$city,$pincode,$items,${order.total},$status,$date")
        }
        return sb.toString()
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        orders: List<OrderRecord>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val content = buildOrdersCsv(orders)
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open file for writing"))
            Result.success(orders.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsv(value: String): String {
        val sanitized = value.replace("\"", "\"\"")
        return "\"$sanitized\""
    }
}
