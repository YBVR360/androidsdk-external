package com.ybvr.ybvrmobiledemoapp.utils

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gsonybvr.reflect.TypeToken
import com.ybvr.ybvrmobiledemoapp.R
import com.ybvr.ybvrmobiledemoapp.data.Video
import java.io.IOException
import java.io.InputStreamReader

class JsonService {

    fun readJsonFromRaw(context: Context, resourceId: Int): String? {
        return try {
            val inputStream = context.resources.openRawResource(resourceId)
            val reader = InputStreamReader(inputStream)
            reader.readText().also {
                reader.close()
            }
        } catch (ex: IOException) {
            ex.printStackTrace()
            null
        }
    }

    fun parseVideosJsonFromRaw(context: Context): MutableList<Video> {
        val jsonString = readJsonFromRaw(context, R.raw.videos)

        return if (jsonString != null) {
            val gson = Gson()
            val jsonObject = JsonParser.parseString(jsonString).asJsonObject
            val jsonArray = jsonObject.getAsJsonArray("videos")
            val listType = object : TypeToken<MutableList<Video>>() {}.type
            gson.fromJson(jsonArray, listType)
        } else {
            mutableListOf()
        }
    }
}