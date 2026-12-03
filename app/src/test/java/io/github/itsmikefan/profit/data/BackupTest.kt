package io.github.itsmikefan.profit.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupTest {
    private fun backup(schema: Int, tables: String) = JSONObject("""{"format":"profit-backup","schema":$schema,"tables":$tables}""")

    @Test fun countsRowsPerTable() {
        val counts = Backup.summary(backup(1, """{"Food":[{"id":"a"},{"id":"b"}],"BodyWeight":[{"id":"c"}]}"""), 1)
        assertEquals(2, counts["Food"])
        assertEquals(1, counts["BodyWeight"])
        assertEquals(0, counts["Exercise"])
    }

    @Test(expected = Backup.Invalid::class) fun rejectsOtherFiles() {
        Backup.summary(JSONObject("""{"hello":1}"""), 1)
    }

    @Test(expected = Backup.Invalid::class) fun rejectsNewerSchema() {
        Backup.summary(backup(2, "{}"), 1)
    }

    @Test(expected = Backup.Invalid::class) fun rejectsRowsWithoutId() {
        Backup.summary(backup(1, """{"Food":[{"name":"x"}]}"""), 1)
    }
}
