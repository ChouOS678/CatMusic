package com.example.catmusic.net

import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

abstract class CommonCallback<T> : Callback<T?> {
    override fun onResponse(call: Call<T?>, response: Response<T?>) {
        if (!response.isSuccessful()) {
            var errorBody: String? = null
            try {
                if (response.errorBody() != null) {
                    errorBody = response.errorBody()!!.string()
                }
            } catch (ignored: Exception) {
            }
            onError(RuntimeException("HTTP " + response.code() + (if (errorBody == null) "" else (": " + errorBody))))
            return
        }

        val body = response.body()
        if (body == null) {
            onError(RuntimeException("Empty response body"))
            return
        }

        val code: Int? = tryGetCode(body)
        if (code != null && code != 0) {
            onError(RuntimeException("error code: " + code))
            return
        }

        onSuccess(body)
    }

    override fun onFailure(call: Call<T?>, t: Throwable) {
        onError(if (t is Exception) t else RuntimeException(t))
    }

    abstract fun onError(e: Exception?)

    abstract fun onSuccess(response: T?)

    companion object {
        private fun tryGetCode(body: Any): Int? {
            try {
                val method = body.javaClass.getMethod("getCode")
                val value = method.invoke(body)
                if (value is Number) {
                    return value.toInt()
                }
            } catch (ignored: Exception) {
            }
            return null
        }
    }
}
