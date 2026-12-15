package com.example.data.local

import androidx.room.TypeConverter
import org.json.JSONArray
import org.json.JSONObject

class AravalliConverters {

    @TypeConverter
    fun fromSaleLineItems(items: List<SaleLineItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("qty", item.qty)
                    put("unit", item.unit)
                    put("rate", item.rate)
                    put("total", item.total)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toSaleLineItems(raw: String): List<SaleLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                SaleLineItem(
                    name = obj.optString("name", ""),
                    qty = obj.optDouble("qty", 1.0),
                    unit = obj.optString("unit", "Piece"),
                    rate = obj.optDouble("rate", 0.0),
                    total = obj.optDouble("total", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromEstimateLineItems(items: List<EstimateLineItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("areaSqft", item.areaSqft)
                    put("rate", item.rate)
                    put("total", item.total)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toEstimateLineItems(raw: String): List<EstimateLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                EstimateLineItem(
                    name = obj.optString("name", ""),
                    areaSqft = obj.optDouble("areaSqft", 0.0),
                    rate = obj.optDouble("rate", 0.0),
                    total = obj.optDouble("total", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
