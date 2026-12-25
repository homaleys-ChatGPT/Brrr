package io.spectral.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.util.concurrent.TimeUnit

class Transport {
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false).build()
    suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            body.string()
        }
    }
}

class BitcoinClient(private val transport: Transport, private val base: String = "https://blockstream.info/api") {
    private suspend fun get(path: String) = transport.execute(Request.Builder().url(base + path).build())
    suspend fun height(): Long = get("/blocks/tip/height").trim().toLong().also { require(it >= 0) }
    suspend fun address(address: String): JSONObject {
        require(address.matches(Regex("[a-zA-Z0-9]{14,90}"))) { "Invalid address format" }
        return JSONObject(get("/address/$address"))
    }
    suspend fun transaction(txid: String): JSONObject {
        require(txid.matches(Regex("[0-9a-fA-F]{64}"))) { "Invalid transaction ID" }
        return JSONObject(get("/tx/$txid"))
    }
}

class EthereumClient(private val transport: Transport, private val endpoint: String = "https://ethereum-rpc.publicnode.com") {
    private suspend fun rpc(method: String, params: org.json.JSONArray): Any {
        val json = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params)
        val request = Request.Builder().url(endpoint).post(json.toString().toRequestBody("application/json".toMediaType())).build()
        val response = JSONObject(transport.execute(request))
        if (response.has("error")) throw IOException("RPC: ${response.getJSONObject("error").optString("message")}")
        if (!response.has("result")) throw IOException("Missing RPC result")
        return response.get("result")
    }
    private fun quantity(value: Any): BigInteger {
        val s = value as? String ?: throw IOException("Invalid quantity")
        require(s.matches(Regex("0x[0-9a-fA-F]+")))
        return BigInteger(s.substring(2), 16)
    }
    suspend fun height(): BigInteger = quantity(rpc("eth_blockNumber", org.json.JSONArray()))
    suspend fun balance(address: String): BigInteger {
        require(address.matches(Regex("0x[0-9a-fA-F]{40}"))) { "Invalid address format" }
        return quantity(rpc("eth_getBalance", org.json.JSONArray().put(address).put("latest")))
    }
    suspend fun transaction(hash: String): JSONObject? {
        require(hash.matches(Regex("0x[0-9a-fA-F]{64}"))) { "Invalid transaction hash" }
        val result = rpc("eth_getTransactionByHash", org.json.JSONArray().put(hash))
        return if (result == JSONObject.NULL) null else result as? JSONObject ?: throw IOException("Invalid transaction")
    }
    suspend fun receipt(hash: String): JSONObject? {
        require(hash.matches(Regex("0x[0-9a-fA-F]{64}"))) { "Invalid transaction hash" }
        val result = rpc("eth_getTransactionReceipt", org.json.JSONArray().put(hash))
        return if (result == JSONObject.NULL) null else result as? JSONObject ?: throw IOException("Invalid receipt")
    }
}
