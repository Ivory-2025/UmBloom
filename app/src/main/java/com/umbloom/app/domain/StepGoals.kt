package com.umbloom.app.domain

/** Steps in one day that win a badge and a plant, as on the server. */
val STEP_GOALS = listOf(3000, 5000, 8000, 10000)

/** The next goal of the day, or null when all are reached. */
fun nextStepGoal(steps: Int): Int? = STEP_GOALS.firstOrNull { steps < it }
