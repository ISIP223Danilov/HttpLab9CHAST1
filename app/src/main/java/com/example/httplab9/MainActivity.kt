package com.example.httplab9

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // Базовый адрес; конкретный ID поста подставляется из поля etPostId
    private val baseUrl = "https://jsonplaceholder.typicode.com/posts/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etPostId = findViewById<EditText>(R.id.etPostId)
        val etUserId = findViewById<EditText>(R.id.etUserId)
        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etBody = findViewById<EditText>(R.id.etBody)
        val btnUpdate = findViewById<Button>(R.id.btnUpdate)
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        val tvLoading = findViewById<TextView>(R.id.tvLoading)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val tvTime = findViewById<TextView>(R.id.tvTime)
        val tvResult = findViewById<TextView>(R.id.tvResult)

        btnUpdate.setOnClickListener {
            val postIdStr = etPostId.text.toString().trim()
            val userIdStr = etUserId.text.toString().trim()
            val title = etTitle.text.toString().trim()
            val body = etBody.text.toString().trim()

            // ---- Проверка полей ввода ----
            if (postIdStr.isEmpty()) {
                etPostId.error = "Введите ID поста"
                return@setOnClickListener
            }
            val postId = postIdStr.toIntOrNull()
            if (postId == null) {
                etPostId.error = "ID поста должен быть числом"
                return@setOnClickListener
            }
            if (userIdStr.isEmpty()) {
                etUserId.error = "Введите userId"
                return@setOnClickListener
            }
            val userId = userIdStr.toIntOrNull()
            if (userId == null) {
                etUserId.error = "userId должен быть числом"
                return@setOnClickListener
            }
            if (title.isEmpty()) {
                etTitle.error = "Введите title"
                return@setOnClickListener
            }
            if (body.isEmpty()) {
                etBody.error = "Введите body"
                return@setOnClickListener
            }

            lifecycleScope.launch {
                setLoading(true, progressBar, tvLoading)
                tvStatus.text = ""
                tvTime.text = ""
                tvResult.text = ""

                val start = System.currentTimeMillis()
                try {
                    val (code, responseBody) = putPost(postId, userId, title, body)
                    val elapsed = System.currentTimeMillis() - start

                    tvStatus.text = "Код ответа: $code ${statusText(code)}"
                    tvTime.text = "Время: $elapsed мс"

                    if (code in 200..299) {
                        tvResult.text = prettyJson(responseBody)
                    } else {
                        tvStatus.text = "Ошибка HTTP: $code ${statusText(code)}"
                        tvResult.text = responseBody
                    }
                } catch (e: IOException) {
                    tvStatus.text = "Ошибка сети: ${e.message}"
                } catch (e: Exception) {
                    tvStatus.text = "Ошибка: ${e.message}"
                } finally {
                    setLoading(false, progressBar, tvLoading)
                }
            }
        }
    }

    private fun setLoading(loading: Boolean, progressBar: ProgressBar, tvLoading: TextView) {
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        tvLoading.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun statusText(code: Int): String = when (code) {
        200 -> "OK"
        201 -> "Created"
        204 -> "No Content"
        301 -> "Moved Permanently"
        302 -> "Found"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        503 -> "Service Unavailable"
        else -> ""
    }

    /**
     * PUT-запрос на https://jsonplaceholder.typicode.com/posts/<postId>
     * Отправляем изменённые userId, title, body.
     */
    private suspend fun putPost(
        postId: Int,
        userId: Int,
        title: String,
        body: String
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val post = Post(
            userId = userId,
            id = postId,
            title = title,
            body = body
        )
        val json = gson.toJson(post)

        val requestBody = json.toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(baseUrl + postId)
            .put(requestBody)
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: ""
            response.code to responseBody
        }
    }

    private fun prettyJson(text: String): String {
        return try {
            val element = gson.fromJson(text, com.google.gson.JsonElement::class.java)
            gson.newBuilder().setPrettyPrinting().create().toJson(element)
        } catch (e: Exception) {
            text
        }
    }
}