package com.vetoer.recordall.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

/**
 * 在真实 SQLite(sqlite-jdbc)上执行 [RecordAllDatabase.MIGRATION_1_2],不需要设备:
 * 按 `1.json` 建库并写入旧数据 → 执行迁移 → 逐表比对 PRAGMA 结构与按 `2.json` 新建的库一致,
 * 并确认旧数据原样保留。Room 打开数据库时比对的正是这些表结构信息。
 */
class Migration1To2Test {
    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
    }

    @After
    fun tearDown() {
        connection.close()
    }

    @Test
    fun migratedSchemaMatchesExportedVersion2() {
        connection.createSchema(version = 1)
        connection.insertVersion1Rows()

        RecordAllDatabase.MIGRATION_1_2.migrate(connection.asSupportDatabase())

        val expected = DriverManager.getConnection("jdbc:sqlite::memory:").use { fresh ->
            fresh.createSchema(version = 2)
            fresh.describeTables()
        }
        assertEquals(expected, connection.describeTables())
    }

    @Test
    fun migrationKeepsExistingRows() {
        connection.createSchema(version = 1)
        connection.insertVersion1Rows()
        val before = connection.dumpRows(LEGACY_TABLES)

        RecordAllDatabase.MIGRATION_1_2.migrate(connection.asSupportDatabase())

        assertEquals(before, connection.dumpRows(LEGACY_TABLES))
        assertEquals(1, connection.count("trackable_items"))
        assertEquals(2, connection.count("event_records"))
        assertEquals(1, connection.count("notes"))
    }

    @Test
    fun migratedTablesStoreChargesAndEnforceVehicleForeignKey() {
        connection.createSchema(version = 1)
        RecordAllDatabase.MIGRATION_1_2.migrate(connection.asSupportDatabase())
        connection.exec("PRAGMA foreign_keys = ON")

        connection.exec(
            "INSERT INTO vehicles VALUES ('car-1', '我的电车', 75.0, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
        connection.exec(
            "INSERT INTO charge_records VALUES ('charge-1', 'car-1', 1760277000000, 'Asia/Shanghai', " +
                "38412.0, 64, 90, 0, 'HOME', 0, NULL, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
        assertEquals(1, connection.count("charge_records"))

        try {
            connection.exec(
                "INSERT INTO charge_records VALUES ('charge-2', 'missing-car', 1760277000000, 'Asia/Shanghai', " +
                    "38500.0, 50, 90, 0, 'HOME', 0, NULL, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
            )
            fail("charge_records.vehicle_id 应受外键约束")
        } catch (expected: SQLException) {
            assertTrue(expected.message.orEmpty().contains("FOREIGN KEY"))
        }
    }

    private fun Connection.createSchema(version: Int) {
        val database = JSONObject(schemaFile(version).readText()).getJSONObject("database")
        val entities = database.getJSONArray("entities")
        for (index in 0 until entities.length()) {
            val entity = entities.getJSONObject(index)
            val tableName = entity.getString("tableName")
            exec(entity.getString("createSql").withTableName(tableName))
            val indices = entity.optJSONArray("indices") ?: continue
            for (indexPosition in 0 until indices.length()) {
                exec(indices.getJSONObject(indexPosition).getString("createSql").withTableName(tableName))
            }
        }
        val setupQueries = database.getJSONArray("setupQueries")
        for (index in 0 until setupQueries.length()) {
            exec(setupQueries.getString(index))
        }
    }

    private fun Connection.insertVersion1Rows() {
        exec(
            "INSERT INTO trackable_items VALUES ('haircut', '理发', '常去的店', 'content_cut', 'coral', 0, " +
                "NULL, 1, 30, 1, 2, NULL, 3, 'PENDING_UPDATE')"
        )
        exec(
            "INSERT INTO event_records VALUES ('event-1', 'haircut', 1746230400000, 'Asia/Shanghai', " +
                "'修短一点', 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
        exec(
            "INSERT INTO event_records VALUES ('event-2', 'haircut', 1743120000000, 'Asia/Shanghai', " +
                "NULL, 1, 5, 5, 2, 'PENDING_DELETE')"
        )
        exec(
            "INSERT INTO notes VALUES ('note-1', '换店', '试试新的店', 'haircut', 'event-1', 1, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
    }

    /** 每张业务表的列、外键和索引,与 Room `TableInfo` 校验的维度一致。 */
    private fun Connection.describeTables(): Map<String, List<String>> {
        return tableNames().associateWith { table ->
            buildList {
                query("PRAGMA table_info(`$table`)").forEach { add("column $it") }
                query("PRAGMA foreign_key_list(`$table`)").forEach { add("foreignKey $it") }
                query("PRAGMA index_list(`$table`)").sortedBy { it["name"] }.forEach { index ->
                    val columns = query("PRAGMA index_info(`${index["name"]}`)").map { it["name"] }
                    add("index ${index["name"]} unique=${index["unique"]} columns=$columns")
                }
            }
        }
    }

    private fun Connection.tableNames(): List<String> {
        return query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table' ORDER BY name"
        ).map { it.getValue("name").orEmpty() }
    }

    private fun Connection.dumpRows(tables: List<String>): Map<String, List<Map<String, String?>>> {
        return tables.associateWith { table -> query("SELECT * FROM `$table` ORDER BY id") }
    }

    private fun Connection.count(table: String): Int {
        return query("SELECT COUNT(*) AS total FROM `$table`").single().getValue("total")!!.toInt()
    }

    private fun Connection.exec(sql: String) {
        createStatement().use { it.execute(sql) }
    }

    private fun Connection.query(sql: String): List<Map<String, String?>> {
        return createStatement().use { statement ->
            statement.executeQuery(sql).use { resultSet ->
                val metaData = resultSet.metaData
                buildList {
                    while (resultSet.next()) {
                        add(
                            (1..metaData.columnCount).associate { column ->
                                metaData.getColumnLabel(column) to resultSet.getString(column)
                            }
                        )
                    }
                }
            }
        }
    }

    /** 迁移只应调用 execSQL;其余方法一律报错,防止迁移悄悄依赖别的能力。 */
    private fun Connection.asSupportDatabase(): SupportSQLiteDatabase {
        val connection = this
        return Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args?.size == 1) {
                connection.exec(args[0] as String)
                null
            } else {
                throw UnsupportedOperationException("迁移不应调用 ${method.name}")
            }
        } as SupportSQLiteDatabase
    }

    private fun schemaFile(version: Int): File {
        val file = File("schemas/com.vetoer.recordall.core.database.RecordAllDatabase/$version.json")
        check(file.isFile) { "找不到 schema 文件 ${file.absolutePath}" }
        return file
    }

    private fun String.withTableName(tableName: String): String = replace("\${TABLE_NAME}", tableName)

    private companion object {
        val LEGACY_TABLES = listOf("trackable_items", "event_records", "notes")
    }
}
