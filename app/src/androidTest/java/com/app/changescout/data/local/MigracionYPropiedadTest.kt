package com.app.changescout.data.local

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.app.changescout.data.auth.AlmacenSesion
import com.app.changescout.data.auth.SupabaseSessionResponse
import com.app.changescout.data.auth.SupabaseUserDto
import com.app.changescout.data.local.entity.ProductoImportadoEntity
import com.app.changescout.data.repository.RepositorioEvaluacionComercialRoom
import com.app.changescout.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class MigracionYPropiedadTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun migracionConservaDatosYRoomValidaElEsquema() {
        val nombre = "fixture-migracion-${System.nanoTime()}"
        // Crear v6 desde el esquema exportado evita depender del serializador binario
        // de MigrationTestHelper. La apertura con Room v7 valida la migracion real.
        val schema = JSONObject(instrumentation.context.assets
            .open("com.app.changescout.data.local.ChangeScoutDatabase/6.json")
            .bufferedReader().use { it.readText() }).getJSONObject("database")
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(instrumentation.targetContext)
                .name(nombre).callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val entities = schema.getJSONArray("entities")
                        for (i in 0 until entities.length()) {
                            val entity = entities.getJSONObject(i)
                            val table = entity.getString("tableName")
                            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                            val indices = entity.getJSONArray("indices")
                            for (j in 0 until indices.length()) {
                                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                            }
                        }
                        val setup = schema.getJSONArray("setupQueries")
                        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Solo crea la fixture v6")
                }).build())
        helper.writableDatabase.apply {
            execSQL("INSERT INTO productos_importados (id,usuarioId,nombre,queryCompetencia,precioFobUsd,fleteUsd,seguroUsd,arancelesUsd,otrosCargosUsd,cantidadDisponible,margenObjetivoPct) VALUES (1,'a','Consola','consola',100,10,0,0,0,5,20)")
            execSQL("INSERT INTO evaluaciones_comerciales (evaluacionId,usuarioId,productoId,competidoresValidos,estadoEvaluacion,evaluadoEnEpochMillis,versionAlgoritmo) VALUES (1,'a',1,3,'VIGENTE',1,'trend-v1')")
        }
        helper.close()
        val db = Room.databaseBuilder(instrumentation.targetContext, ChangeScoutDatabase::class.java, nombre)
            .addMigrations(MigracionesBaseDatosChangeScout.MIGRATION_6_7).build()
        try {
            db.openHelper.writableDatabase.query("SELECT usuarioId,huellaFicha,contextoMercado FROM evaluaciones_comerciales").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals("a", cursor.getString(0))
                assertTrue(cursor.isNull(1)); assertTrue(cursor.isNull(2))
            }
        } finally {
            db.close()
            instrumentation.targetContext.deleteDatabase(nombre)
        }
    }

    @Test fun noGuardaLecturasDeOtraCuentaNiDeFichaModificada() = runBlocking {
        val context = object : ContextWrapper(instrumentation.targetContext) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("fixture-sesion-${javaClass.simpleName}", Context.MODE_PRIVATE)
        }
        val almacen = AlmacenSesion(context)
        fun login(id: String) = almacen.guardar(SupabaseSessionResponse("fixture", "fixture", SupabaseUserDto(id, "$id@example.invalid")))
        val db = Room.inMemoryDatabaseBuilder(context, ChangeScoutDatabase::class.java).build()
        try {
            login("a")
            val producto = ProductoImportado(1, "Consola", "consola", ComponentesCostoImportacion(100.0, 0.0, 0.0, 0.0), 5)
            db.productoImportadoDao().insertar(ProductoImportadoEntity.fromDomain(producto, "a"))
            val lectura = EvaluacionComercial(0, 1, 100.0, 380.0, 3.8, 500.0,
                competidoresValidos = 3, margenNetoPct = 24.0, metricasTendencia = null,
                veredicto = VeredictoComercial.SALUDABLE, estadoEvaluacion = EstadoEvaluacion.VIGENTE,
                evaluadoEn = Instant.now(), versionAlgoritmo = "test", trazaProveedor = null, huellaFicha = producto.huellaFicha())
            val repo = RepositorioEvaluacionComercialRoom(db.evaluacionComercialDao(), almacen, db)
            login("b")
            assertTrue(runCatching { repo.guardarEvaluacion(lectura, producto) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(db.evaluacionComercialDao().obtenerHistorial("b", 1, 10).isEmpty())
            login("a")
            db.productoImportadoDao().upsert(ProductoImportadoEntity.fromDomain(producto.copy(queryCompetencia = "otra consola"), "a"))
            assertTrue(runCatching { repo.guardarEvaluacion(lectura, producto) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(db.evaluacionComercialDao().obtenerHistorial("a", 1, 10).isEmpty())
            db.productoImportadoDao().upsert(ProductoImportadoEntity.fromDomain(producto, "a"))
            repo.guardarEvaluacion(lectura, producto)
            assertEquals(1, db.evaluacionComercialDao().obtenerHistorial("a", 1, 10).size)
        } finally {
            db.close(); almacen.limpiar()
        }
    }
}
