package com.api.skypulse.main
import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.View

import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import com.api.skypulse.R
import com.api.skypulse.databinding.ActivityMainBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }
    // Add a TAG for logging
    private val TAG = "MainActivityWeather"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)

        // Apply window insets to the root view
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }

        fetchWeatherData("Jaipur") // Initial fetch
        SearchCity()
    }

    private fun SearchCity() {
        val searchview = binding.searchView
        searchview.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                Log.d(TAG, "onQueryTextSubmit: query submitted - '$query'")
                if (query != null && query.isNotBlank()) {
                    fetchWeatherData(query)
                    searchview.clearFocus() // Optional: Hide keyboard after search
                } else {
                    Log.d(TAG, "onQueryTextSubmit: query is null or blank")
                }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                // You can add logging here if needed, e.g., Log.d(TAG, "onQueryTextChange: $newText")
                return true
            }
        })
    }

    private fun fetchWeatherData(city_name: String) {
        Log.d(TAG, "fetchWeatherData: Fetching weather for city: $city_name")
        val retrofit = Retrofit.Builder()
            .addConverterFactory(GsonConverterFactory.create())
            .baseUrl("https://api.openweathermap.org/data/2.5/")
            .build().create(ApiInterface::class.java)
        val response =
            retrofit.getWeatherData(city_name, "2553a908ba48d63dd91ba765c83cacad", "metric")

        response.enqueue(object : Callback<SkyPulse> {
            @SuppressLint("SetTextI18n")
            override fun onResponse(call: Call<SkyPulse>, response: Response<SkyPulse>) {
                Log.d(TAG, "API onResponse: Received response for $city_name. Code: ${response.code()}")
                val responseBody = response.body()
                if (response.isSuccessful && responseBody != null) {
                    Log.d(TAG, "API onResponse: Response successful for $city_name. Data: $responseBody")
                    val temperature = responseBody.main.temp.toString()
                    val humidity = responseBody.main.humidity.toString()
                    val windSpeed = responseBody.wind.speed
                    val sunRise = responseBody.sys.sunrise.toLong()
                    val sunSet = responseBody.sys.sunset.toLong()
                    val seaLevel = responseBody.main.pressure
                    val condition = responseBody.weather.firstOrNull()?.main ?: "unknown"
                    val maxTemp = responseBody.main.temp_max
                    val minTemp = responseBody.main.temp_min

                    binding.temp.text = "$temperature °C"
                    binding.weather.text = condition
                    binding.maxTemp.text = "Max Temp: $maxTemp °C"
                    binding.minTemp.text = "Min Temp: $minTemp °C"
                    binding.humidity.text = "$humidity %"
                    binding.windSpeed.text = "$windSpeed m/s"
                    binding.sunrise.text = "${time(sunRise)}"
                    binding.sunset.text = time(sunSet)
                    binding.sea.text = "$seaLevel hpa"
                    binding.condition.text = condition // Displaying condition
                    binding.day.text = dayName(System.currentTimeMillis())
                    binding.date.text = date()
                    binding.cityName.text = city_name.capitalizeWords()
                    changeIMagesAccordingToWeatherCondition(condition)
                } else {
                    Log.e(TAG, "API onResponse: Response not successful or body is null for $city_name. Code: ${response.code()}, Message: ${response.message()}, Body: $responseBody")
                }
            }

            override fun onFailure(call: Call<SkyPulse>, t: Throwable) {
                Log.e(TAG, "API onFailure: API call failed for $city_name", t)
            }
        })
    }

    // Helper function to capitalize city name words
    fun String.capitalizeWords(): String = split(" ").joinToString(" ") { it.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString() } }

    private fun changeIMagesAccordingToWeatherCondition(conditions: String) {
        Log.d(TAG, "changeIMagesAccordingToWeatherCondition: Condition - $conditions")
        when (conditions.lowercase(Locale.getDefault())) { // Use lowercase for robust matching
            "clear", "sunny", "clear sky" -> {
                binding.root.setBackgroundResource(R.drawable.sunny_background)
                binding.lottieAnimationView.setAnimation(R.raw.sun)
            }
            "haze", "partly clouds", "clouds", "mist", "foggy", "overcast" -> {
                binding.root.setBackgroundResource(R.drawable.cloud_background)
                binding.lottieAnimationView.setAnimation(R.raw.cloud)
            }
            "light rain", "rain", "thunderstorm", "drizzle", "moderate rain", "showers", "heavy rain" -> {
                binding.root.setBackgroundResource(R.drawable.rain_background)
                binding.lottieAnimationView.setAnimation(R.raw.rain)
            }
            "light snow", "snow", "moderate snow", "heavy snow", "blizzard" -> {
                binding.root.setBackgroundResource(R.drawable.snow_background)
                binding.lottieAnimationView.setAnimation(R.raw.snow)
            }
            else -> {
                Log.d(TAG, "changeIMagesAccordingToWeatherCondition: Condition '$conditions' not matched, defaulting to sunny.")
                binding.root.setBackgroundResource(R.drawable.sunny_background)
                binding.lottieAnimationView.setAnimation(R.raw.sun)
            }
        }
        binding.lottieAnimationView.playAnimation()
    }

    fun dayName(timeStamp: Long): String {
        val sdf = SimpleDateFormat("EEEE", Locale.getDefault())
        return sdf.format(Date(timeStamp)) // Pass the timestamp to Date()
    }

    private fun date(): String {
        val sdf = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()) // Changed to MMMM for full month name
        return sdf.format(Date())
    }

    private fun time(timeStamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(timeStamp * 1000))
    }
}