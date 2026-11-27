package ar.edu.anden

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class Robot(
    val id: String,
    val sector: String,
    val battery: Int,
    val reviewed: Boolean = false
)
class InvalidFleetException(message: String) : Exception(message)
interface FleetApi {
    @GET("fleet") suspend fun read(): List<Robot>
}

class FleetStore(context: Context) : SQLiteOpenHelper(context, "anden.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE fleet(id TEXT PRIMARY KEY, sector TEXT NOT NULL, battery INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE inspections(id TEXT PRIMARY KEY)")
        db.execSQL("INSERT INTO fleet VALUES ('DEMO-01','Taller (muestra)',68)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS inspections(id TEXT PRIMARY KEY)")
        }
    }

    fun read(): List<Robot> = readableDatabase.rawQuery(
        """
        SELECT f.id, f.sector, f.battery, (i.id IS NOT NULL) AS reviewed
        FROM fleet f
        LEFT JOIN inspections i ON f.id = i.id
        ORDER BY f.id
        """.trimIndent(),
        null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Robot(
                        id = cursor.getString(0),
                        sector = cursor.getString(1),
                        battery = cursor.getInt(2),
                        reviewed = cursor.getInt(3) == 1
                    )
                )
            }
        }
    }

    fun markReviewed(id: String) {
        val values = ContentValues().apply { put("id", id) }
        writableDatabase.insertWithOnConflict("inspections", null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun replace(rows: List<Robot>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("fleet", null, null)
            rows.forEach { robot ->
                val values = ContentValues().apply {
                    put("id", robot.id)
                    put("sector", robot.sector)
                    put("battery", robot.battery)
                }
                db.insertOrThrow("fleet", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

class FleetRepository(context: Context) {
    private val store = FleetStore(context)
    private val api = Retrofit.Builder().baseUrl("http://localhost:8765/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(FleetApi::class.java)

    fun local() = store.read()

    fun markReviewed(id: String): List<Robot> {
        store.markReviewed(id)
        return local()
    }

    suspend fun refresh(): List<Robot> {
        val incoming = api.read()
        val invalid = incoming.firstOrNull { it.battery !in 0..100 }
        if (invalid != null) {
            throw InvalidFleetException(
                "Ronda rechazada: ${invalid.id} tiene batería fuera de rango (${invalid.battery}%)"
            )
        }
        store.replace(incoming)
        return local()
    }

    fun close() = store.close()
}