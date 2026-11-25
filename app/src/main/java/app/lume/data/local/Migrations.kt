package app.lume.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2 (0.15.7): o rascunho passa a guardar geometria (corte +
 * giro + endireitar) e texto sobre a foto. Colunas anuláveis, sem
 * valor padrão: rascunhos antigos ganham NULL e abrem com geometria
 * identidade e texto vazio — nada se perde, nada quebra.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE drafts ADD COLUMN geometryJson TEXT")
        db.execSQL("ALTER TABLE drafts ADD COLUMN textOverlayJson TEXT")
    }
}
