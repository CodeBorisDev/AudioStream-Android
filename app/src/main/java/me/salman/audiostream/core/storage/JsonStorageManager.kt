package me.salman.audiostream.core.storage

import me.salman.audiostream.model.ApplicationSettings
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object JsonStorageManager {

    fun saveSettings(settings: ApplicationSettings, file: File) {
        try {
            val json = JSONObject().apply {
                put("darkTheme", settings.darkTheme)
                put("autoConnect", settings.autoConnect)
                put("rememberLastDevice", settings.rememberLastDevice)
                put("keepScreenAwake", settings.keepScreenAwake)
                put("debugMode", settings.debugMode)
                put("bufferSizeMs", settings.bufferSizeMs.toDouble())
                put("volume", settings.volume.toDouble())
                put("serverIp", settings.serverIp)
                put("serverPort", settings.serverPort)
                put("timeoutSec", settings.timeoutSec)
                put("connectionMode", settings.connectionMode.name)
            }
            file.writeText(json.toString(2), Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadSettings(file: File): ApplicationSettings {
        if (!file.exists()) return ApplicationSettings()
        return try {
            val text = file.readText(Charsets.UTF_8)
            val json = JSONObject(text)
            val modeStr = json.optString("connectionMode", ConnectionMode.WI_FI_UDP.name)
            val mode = try { ConnectionMode.valueOf(modeStr) } catch (_: Exception) { ConnectionMode.WI_FI_UDP }
            ApplicationSettings(
                darkTheme = json.optBoolean("darkTheme", true),
                autoConnect = json.optBoolean("autoConnect", false),
                rememberLastDevice = json.optBoolean("rememberLastDevice", true),
                keepScreenAwake = json.optBoolean("keepScreenAwake", false),
                debugMode = json.optBoolean("debugMode", true),
                bufferSizeMs = json.optDouble("bufferSizeMs", 20.0).toFloat(),
                volume = json.optDouble("volume", 85.0).toFloat(),
                serverIp = json.optString("serverIp", "192.168.1.101"),
                serverPort = json.optInt("serverPort", 5000),
                timeoutSec = json.optInt("timeoutSec", 10),
                connectionMode = mode
            )
        } catch (e: Exception) {
            ApplicationSettings()
        }
    }

    fun saveDevices(devices: List<Device>, file: File) {
        try {
            val array = JSONArray()
            for (dev in devices) {
                val obj = JSONObject().apply {
                    put("id", dev.id)
                    put("name", dev.name)
                    put("ipAddress", dev.ipAddress)
                    put("port", dev.port)
                    put("status", dev.status)
                    put("pingMs", dev.pingMs)
                    put("type", dev.type.name)
                    put("isSelected", dev.isSelected)
                }
                array.put(obj)
            }
            file.writeText(array.toString(2), Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadDevices(file: File): List<Device> {
        if (!file.exists()) return emptyList()
        return try {
            val text = file.readText(Charsets.UTF_8)
            val array = JSONArray(text)
            val list = mutableListOf<Device>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val typeStr = obj.optString("type", "DESKTOP")
                val deviceType = try { DeviceType.valueOf(typeStr) } catch (e: Exception) { DeviceType.DESKTOP }
                list.add(
                    Device(
                        id = obj.optString("id", "dev_$i"),
                        name = obj.optString("name", "Audio Server"),
                        ipAddress = obj.optString("ipAddress", "192.168.1.101"),
                        port = obj.optInt("port", 5000),
                        status = obj.optString("status", "Offline"),
                        pingMs = obj.optInt("pingMs", 0),
                        type = deviceType,
                        isSelected = obj.optBoolean("isSelected", false)
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }
}
