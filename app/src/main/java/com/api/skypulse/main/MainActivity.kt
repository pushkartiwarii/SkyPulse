package com.api.skypulse.main

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.api.skypulse.R
import com.api.skypulse.databinding.ActivityMainBinding
// It's good practice to have the LottieAnimationView import if you interact with its specific methods,
// though ViewBinding might make it work without it for basic visibility and play/cancel.
import com.airbnb.lottie.LottieAnimationView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), OnMapReadyCallback {
    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }
    private val TAG = "MainActivityWeather"

    private lateinit var requestPermissionLauncher: ActivityResultLauncher<String>
    private lateinit var speechInputLauncher: ActivityResultLauncher<Intent>
    private var mMap: GoogleMap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map_container) as SupportMapFragment?
        mapFragment?.getMapAsync(this)

        requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startVoiceInput()
            } else {
                Toast.makeText(this, "Microphone permission denied. Voice search disabled.", Toast.LENGTH_LONG).show()
            }
        }

        speechInputLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val speechResult: ArrayList<String>? = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                if (speechResult != null && speechResult.isNotEmpty()) {
                    val spokenText = speechResult[0]
                    binding.searchView.setQuery(spokenText, true)
                } else {
                    Toast.makeText(this, "Could not recognize speech.", Toast.LENGTH_SHORT).show()
                }
            } else {
                Log.d(TAG, "Speech input failed or cancelled. Result code: ${result.resultCode}")
            }
        }

        fetchWeatherData("Jaipur") // Initial fetch
        SearchCity()

        binding.voiceSearchButton.setOnClickListener {
            checkAndRequestAudioPermission()
        }

        binding.whatsappShareButton.setOnClickListener {
            shareWeatherToWhatsApp()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        Log.d(TAG, "Map is ready.")
    }

    private fun updateMapLocation(latitude: Double, longitude: Double, cityName: String) {
        mMap?.let { map ->
            val location = LatLng(latitude, longitude)
            map.clear()
            map.addMarker(MarkerOptions().position(location).title(cityName))
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(location, 10f))
            Log.d(TAG, "Updating map to $cityName at $latitude, $longitude")
        } ?: run {
            Log.e(TAG, "Map is not initialized yet, cannot update location.")
        }
    }

    private fun checkAndRequestAudioPermission() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED -> {
                startVoiceInput()
            }
            shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) -> {
                Toast.makeText(this, "Microphone access is required for voice search.", Toast.LENGTH_LONG).show()
                requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak the city name")

        try {
            speechInputLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Speech input is not supported on this device.", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "Speech input not supported", e)
        }
    }

    private fun SearchCity() {
        val searchview = binding.searchView
        searchview.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                Log.d(TAG, "onQueryTextSubmit: query submitted - '$query'")
                if (query != null && query.isNotBlank()) {
                    fetchWeatherData(query)
                    searchview.clearFocus() // Hide keyboard
                } else {
                    Log.d(TAG, "onQueryTextSubmit: query is null or blank")
                }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                return true
            }
        })
    }

    private fun fetchWeatherData(city_name: String) {
        // Show loader before starting the fetch
        binding.searchLoaderView.visibility = View.VISIBLE
        binding.searchLoaderView.playAnimation()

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
                // Hide loader as soon as response is received
                binding.searchLoaderView.visibility = View.GONE
                binding.searchLoaderView.cancelAnimation()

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
                    val latitude = responseBody.coord.lat
                    val longitude = responseBody.coord.lon

                    binding.temp.text = "$temperature °C"
                    binding.weather.text = condition
                    binding.maxTemp.text = "Max Temp: $maxTemp °C"
                    binding.minTemp.text = "Min Temp: $minTemp °C"
                    binding.humidity.text = "$humidity %"
                    binding.windSpeed.text = "$windSpeed m/s"
                    binding.sunrise.text = "${time(sunRise)}"
                    binding.sunset.text = time(sunSet)
                    binding.sea.text = "$seaLevel hpa"
                    binding.condition.text = condition
                    binding.day.text = dayName(System.currentTimeMillis())
                    binding.date.text = date()
                    binding.cityName.text = city_name.capitalizeWords()
                    changeIMagesAccordingToWeatherCondition(condition)

                    updateMapLocation(latitude, longitude, city_name.capitalizeWords())

                } else {
                    Log.e(TAG, "API onResponse: Response not successful or body is null for $city_name. Code: ${response.code()}, Message: ${response.message()}, Body: $responseBody")
                }
            }

            override fun onFailure(call: Call<SkyPulse>, t: Throwable) {
                // Hide loader on failure
                binding.searchLoaderView.visibility = View.GONE
                binding.searchLoaderView.cancelAnimation()

                Log.e(TAG, "API onFailure: API call failed for $city_name", t)
                Toast.makeText(this@MainActivity, "Failed to fetch weather data. Please try again.", Toast.LENGTH_LONG).show()
            }
        })
    }

    private fun shareWeatherToWhatsApp() {
        val cityName = binding.cityName.text.toString()
        val temp = binding.temp.text.toString()
        val weatherCondition = binding.weather.text.toString()
        // Ensure you are getting the full text for max/min temp if that's how it's stored
        val maxTempText = binding.maxTemp.text.toString() // e.g., "Max Temp: 30.00 °C"
        val minTempText = binding.minTemp.text.toString() // e.g., "Min Temp: 20.00 °C"
        val humidityText = binding.humidity.text.toString() // e.g., "50 %"
        val windSpeedText = binding.windSpeed.text.toString() // e.g., "5.0 m/s"

        // Basic check to see if there's actual data to share
        if (cityName.isBlank() || cityName == "Jaipur" && temp == "00.00 °C") {
            Toast.makeText(this, "Weather data not available to share yet. Please search for a city first.", Toast.LENGTH_LONG).show()
            return
        }

        val shareMessage = """
            Weather Update for: *$cityName*
            Temperature: $temp
            Condition: $weatherCondition
            $maxTempText
            $minTempText
            Humidity: $humidityText
            Wind Speed: $windSpeedText
            
            Shared from SkyPulse App!
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "text/plain"
        intent.putExtra(Intent.EXTRA_TEXT, shareMessage)
        intent.setPackage("com.whatsapp") // Target WhatsApp directly

        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "WhatsApp not installed on this device.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "WhatsApp not installed", e)
            // Fallback: If WhatsApp is not installed, you can offer a generic share chooser
            // val chooserIntent = Intent(Intent.ACTION_SEND)
            // chooserIntent.type = "text/plain"
            // chooserIntent.putExtra(Intent.EXTRA_TEXT, shareMessage)
            // try {
            //     startActivity(Intent.createChooser(chooserIntent, "Share Weather Via"))
            // } catch (e2: ActivityNotFoundException) {
            //     // Handle case where no app can handle the share intent
            //     Toast.makeText(this, "No app found to share this content.", Toast.LENGTH_LONG).show()
            // }
        }
    }

    fun String.capitalizeWords(): String = split(" ").joinToString(" ") { it.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString() } }

    private fun changeIMagesAccordingToWeatherCondition(conditions: String) {
        Log.d(TAG, "changeIMagesAccordingToWeatherCondition: Condition - $conditions")
        when (conditions.lowercase(Locale.getDefault())) {
            "clear", "sunny", "clear sky" -> {
                binding.main.setBackgroundResource(R.drawable.sunny_background)
                binding.lottieAnimationView.setAnimation(R.raw.sun)
            }
            "haze", "partly clouds", "clouds", "mist", "foggy", "overcast" -> {
                binding.main.setBackgroundResource(R.drawable.cloud_background)
                binding.lottieAnimationView.setAnimation(R.raw.cloud)
            }
            "light rain", "rain", "thunderstorm", "drizzle", "moderate rain", "showers", "heavy rain" -> {
                binding.main.setBackgroundResource(R.drawable.rain_background)
                binding.lottieAnimationView.setAnimation(R.raw.rain)
            }
            "light snow", "snow", "moderate snow", "heavy snow", "blizzard" -> {
                binding.main.setBackgroundResource(R.drawable.snow_background)
                binding.lottieAnimationView.setAnimation(R.raw.snow)
            }
            else -> {
                Log.d(TAG, "changeIMagesAccordingToWeatherCondition: Condition '$conditions' not matched, defaulting to sunny.")
                binding.main.setBackgroundResource(R.drawable.sunny_background)
                binding.lottieAnimationView.setAnimation(R.raw.sun)
            }
        }
        binding.lottieAnimationView.playAnimation()
    }

    fun dayName(timeStamp: Long): String {
        val sdf = SimpleDateFormat("EEEE", Locale.getDefault())
        return sdf.format(Date(timeStamp))
    }

    private fun date(): String {
        val sdf = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun time(timeStamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(timeStamp * 1000))
    }
}