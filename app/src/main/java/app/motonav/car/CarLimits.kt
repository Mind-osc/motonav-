package app.motonav.car

import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager

/** Πόσες γραμμές δέχεται η λίστα σε αυτό το αυτοκίνητο (συνήθως 6). */
object CarLimits {
    fun list(c: CarContext): Int = runCatching {
        c.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
    }.getOrDefault(6).coerceIn(1, 12)
}
