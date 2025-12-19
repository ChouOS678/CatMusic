package com.example.catmusic.arch

class Resource<T> private constructor(val status: Status?, val data: T?, val error: Exception?) {
    enum class Status {
        LOADING,
        SUCCESS,
        ERROR
    }

    companion object {
        fun <T> loading(): Resource<T?> {
            return Resource<T?>(Status.LOADING, null, null)
        }

        fun <T> success(data: T?): Resource<T?> {
            return Resource<T?>(Status.SUCCESS, data, null)
        }

        fun <T> error(error: Exception?): Resource<T?> {
            return Resource<T?>(Status.ERROR, null, error)
        }
    }
}

