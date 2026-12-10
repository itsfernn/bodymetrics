package com.bodymetrics.app.ble

/**
 * Approximate RENPHO body-composition estimates from weight, height, age, sex
 * and bio-impedance, following the regressions documented for the ES-CS20M.
 * These are estimates of the vendor algorithm, not its proprietary
 * implementation. Pure and unit-testable.
 */
object RenphoBodyComposition {

    /** Body fat % from BMI, age and impedance (ohms). */
    fun bodyFatPercent(
        weightKg: Double,
        heightM: Double,
        age: Int,
        isMale: Boolean,
        resistanceOhm: Int,
    ): Double {
        if (heightM <= 0.0 || resistanceOhm <= 0) return 0.0
        val bmi = weightKg / (heightM * heightM)
        val value = if (isMale) {
            1.524 * bmi + 0.103 * age - 21.992 - 500.0 / resistanceOhm
        } else {
            1.545 * bmi + 0.097 * age - 12.689 - 500.0 / resistanceOhm
        }
        return value.coerceIn(1.0, 60.0)
    }

    fun waterPercent(bodyFatPercent: Double, isMale: Boolean): Double =
        (if (isMale) 72.202 - 0.72223 * bodyFatPercent else 68.651 - 0.68725 * bodyFatPercent)
            .coerceIn(20.0, 80.0)

    fun skeletalMusclePercent(bodyFatPercent: Double, isMale: Boolean): Double =
        (if (isMale) 64.713 - 0.65508 * bodyFatPercent else 58.390 - 0.58654 * bodyFatPercent)
            .coerceIn(17.5, 70.0)

    fun boneMassKg(weightKg: Double, bodyFatPercent: Double, isMale: Boolean): Double {
        val softLeanPct =
            (if (isMale) 94.992 - 0.94969 * bodyFatPercent else 93.988 - 0.93960 * bodyFatPercent)
                .coerceIn(0.0, 100.0)
        val softLeanKg = (weightKg * softLeanPct / 100.0).coerceIn(3.75, 110.0)
        val fatKg = bodyFatPercent * weightKg / 100.0
        return (weightKg - softLeanKg - fatKg).coerceIn(1.0, 7.0)
    }

    fun proteinPercent(bodyFatPercent: Double, isMale: Boolean): Double =
        (if (isMale) 22.787 - 0.22735 * bodyFatPercent else 25.340 - 0.30245 * bodyFatPercent)
            .coerceIn(5.0, 24.0)
}
