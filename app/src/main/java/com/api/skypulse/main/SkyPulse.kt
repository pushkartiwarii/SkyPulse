package com.api.skypulse.main

import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.Call


data class SkyPulse(
    val base: String,
    val clouds: Clouds,
    val cod: Int,
    val coord: Coord,
    val dt: Int,
    val id: Int,
    val main:Temp,
    val name: String,
    val sys: Sys,
    val timezone: Int,
    val visibility: Int,
    val weather: List<Weather>,
    val wind: Wind
)
