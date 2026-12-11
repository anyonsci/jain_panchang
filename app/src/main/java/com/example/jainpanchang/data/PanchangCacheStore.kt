package com.example.jainpanchang.data

import android.content.Context
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

object PanchangCacheStore {
    private const val FILE_NAME = "panchang_month.cache"
    private const val TEMP_SUFFIX = ".tmp"

    @Volatile
    private var loaded: CachedMonth? = null

    fun getLoaded(): CachedMonth? = loaded

    fun clearMemoryCache() {
        loaded = null
    }

    fun zoneId(location: UserLocation): ZoneId = try {
        ZoneId.of(location.timezone)
    } catch (_: Exception) {
        ZoneId.of("Asia/Kolkata")
    }

    fun currentYearMonth(location: UserLocation): YearMonth =
        YearMonth.now(zoneId(location))

    suspend fun ensureCurrentMonth(context: Context, location: UserLocation? = null) {
        val loc = location ?: WidgetLocationCache.resolve(context)
        val yearMonth = currentYearMonth(loc)

        val currentLoaded = loaded
        if (currentLoaded != null && currentLoaded.isValidFor(loc, yearMonth)) {
            return
        }

        val cached = loadFromDisk(context)
        if (cached != null && cached.isValidFor(loc, yearMonth)) {
            loaded = cached
            return
        }

        val built = buildMonth(loc, yearMonth)
        saveToDisk(context, built)
        loaded = built
    }

    suspend fun getTodayWithLocation(context: Context, location: UserLocation? = null): Pair<UserLocation, PanchangResult>? {
        val cached = loaded ?: loadFromDisk(context)
        
        // Priority: Explicitly passed location > Cached location > DataStore resolve
        val loc = location ?: (cached?.location ?: WidgetLocationCache.resolve(context))
        
        val zone = zoneId(loc)
        val today = LocalDate.now(zone)
        val yearMonth = YearMonth.from(today)

        if (cached != null && cached.isValidFor(loc, yearMonth)) {
            loaded = cached
            cached.days[today]?.let { return loc to it }
        }

        // Only if cache is missing or for a different month do we fall back to manual calculation.
        return try {
            val result = PanchangCalculator.calculate(
                date = today,
                latitude = loc.latitude,
                longitude = loc.longitude,
                timezone = loc.timezone,
            )
            
            // Ensure today's data is persisted to disk to avoid repeated calculations in 
            // the widget process, while avoiding a full month generation.
            val newCache = if (cached != null && cached.isValidFor(loc, yearMonth)) {
                val updatedDays = cached.days.toMutableMap()
                updatedDays[today] = result
                cached.copy(days = updatedDays)
            } else {
                CachedMonth(loc, yearMonth, mapOf(today to result))
            }
            saveToDisk(context, newCache)
            loaded = newCache

            loc to result
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getToday(context: Context): PanchangResult? = getTodayWithLocation(context)?.second

    fun getDay(date: LocalDate): PanchangResult? = loaded?.days?.get(date)

    fun invalidate(context: Context? = null) {
        loaded = null
        context?.let { ctx ->
            runCatching {
                cacheFile(ctx).takeIf { it.exists() }?.delete()
            }
        }
    }

    private fun buildMonth(location: UserLocation, yearMonth: YearMonth): CachedMonth {
        val monthStart = yearMonth.atDay(1)
        val gridDates = GridDates.gridDatesForMonth(monthStart)
        val days = linkedMapOf<LocalDate, PanchangResult>()
        for (date in gridDates) {
            days[date] = PanchangCalculator.calculate(
                date = date,
                latitude = location.latitude,
                longitude = location.longitude,
                timezone = location.timezone,
            )
        }
        return CachedMonth(location, yearMonth, days)
    }

    private fun cacheFile(context: Context): File = File(context.filesDir, FILE_NAME)

    private fun loadFromDisk(context: Context): CachedMonth? {
        val file = cacheFile(context)
        if (!file.exists()) return null
        return runCatching { PanchangMonthCache.decode(file.readText()) }.getOrNull()
    }

    private fun saveToDisk(context: Context, cached: CachedMonth) {
        val dir = context.filesDir
        val temp = File(dir, FILE_NAME + TEMP_SUFFIX)
        val target = File(dir, FILE_NAME)
        runCatching {
            temp.writeText(PanchangMonthCache.encode(cached))
            temp.renameTo(target)
        }
    }
}
