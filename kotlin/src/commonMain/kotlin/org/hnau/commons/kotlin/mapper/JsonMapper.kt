package org.hnau.commons.kotlin.mapper

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

fun <T> Json.toMapper(
    serializer: KSerializer<T>,
): Mapper<String, T> = Mapper(
    direct = { json -> decodeFromString(serializer, json) },
    reverse = { value -> encodeToString(serializer, value) },
)

fun <T> Json.toJsonElementMapper(
    serializer: KSerializer<T>,
): Mapper<JsonElement, T> = Mapper(
    direct = { json -> decodeFromJsonElement(serializer, json) },
    reverse = { value -> encodeToJsonElement(serializer, value) },
)
