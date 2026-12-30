package com.irox.bera

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.irox.bera.data.BeraBulletin
import com.irox.bera.data.BeraParser
import com.irox.bera.data.BeraRepository
import com.irox.bera.data.DaySelector
import com.irox.bera.data.GeoPoint
import com.irox.bera.data.LocalWeather
import com.irox.bera.data.LocationHelper
import com.irox.bera.data.Massif
import com.irox.bera.data.MassifLocator
import com.irox.bera.data.MassifMatch
import com.irox.bera.data.NetworkMonitor
import com.irox.bera.data.TargetDay
import com.irox.bera.data.WeatherRepository
import com.irox.bera.sync.DailySyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class AppScreen {
    HOME,
    MAP,
    DETAIL,
}

data class UiState(
    val loading: Boolean = false,
    val permissionNeeded: Boolean = true,
    val status: String = "Autorisez la localisation pour trouver le BERA de votre massif.",
    val error: String? = null,
    val location: GeoPoint? = null,
    val match: MassifMatch? = null,
    val selectedMassif: Massif? = null,
    val manualMassif: Boolean = false,
    val massifs: List<Massif> = emptyList(),
    val targetDay: TargetDay = TargetDay.TODAY,
    val targetDate: LocalDate = LocalDate.now(),
    val bulletin: BeraBulletin? = null,
    val localWeather: LocalWeather? = null,
    val fromCache: Boolean = false,
    val cacheLabel: String? = null,
    val usingTomorrowPreview: Boolean = false,
    val screen: AppScreen = AppScreen.HOME,
    val storedDates: List<String> = emptyList(),
    val mapDate: String? = null,
    val mapRegion: String = "Alpes",
    val mapRisks: Map<Int, Int?> = emptyMap(),
    val detailBulletin: BeraBulletin? = null,
    val syncLabel: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val locator = MassifLocator(application)
    private val locationHelper = LocationHelper(application)
    private val beraRepository = BeraRepository(application)
    private val weatherRepository = WeatherRepository()

    private val _state = MutableStateFlow(
        UiState(
            massifs = locator.all().sortedBy { it.title },
            targetDay = DaySelector.targetDay(),
            targetDate = DaySelector.targetDate(),
        )
    )
    val state: StateFlow<UiState> = _state

    init {
        DailySyncScheduler.ensureScheduled(application)
        refreshStoredCatalog()
        prefetchFrancePack()
    }

    fun onPermissionResult(granted: Boolean) {
        _state.update { it.copy(permissionNeeded = !granted) }
        if (granted) {
            refresh()
        } else {
            _state.update {
                it.copy(
                    loading = false,
                    error = "La localisation est nécessaire pour identifier le massif BERA.",
                    status = "Permission de localisation refusée.",
                )
            }
        }
    }

    fun selectMassif(code: Int) {
        val massif = locator.byCode(code) ?: return
        _state.update {
            it.copy(
                selectedMassif = massif,
                manualMassif = true,
                match = MassifMatch(massif, inside = it.match?.massif?.code == code && it.match.inside, distanceKm = 0.0),
            )
        }
        refresh(keepLocation = true)
    }

    fun showHome() {
        _state.update { it.copy(screen = AppScreen.HOME, detailBulletin = null) }
    }

    fun showMap() {
        refreshStoredCatalog()
        _state.update { it.copy(screen = AppScreen.MAP, detailBulletin = null) }
        if (_state.value.storedDates.isEmpty()) {
            prefetchFrancePack()
        }
    }

    fun selectMapDate(date: String) {
        _state.update { it.copy(mapDate = date) }
        loadMapRisks(date)
    }

    fun selectMapRegion(region: String) {
        _state.update { it.copy(mapRegion = region) }
    }

    fun openStoredMassif(code: Int) {
        val date = _state.value.mapDate ?: return
        val bundle = beraRepository.cached(date) ?: return
        val bulletin = BeraParser.parseForMassif(bundle.xml, code) ?: return
        _state.update { it.copy(detailBulletin = bulletin, screen = AppScreen.DETAIL) }
    }

    fun closeDetail() {
        _state.update { it.copy(screen = AppScreen.MAP, detailBulletin = null) }
    }

    fun refresh(keepLocation: Boolean = false) {
        viewModelScope.launch {
            val now = DaySelector.nowParis()
            val targetDay = DaySelector.targetDay(now)
            val targetDate = DaySelector.targetDate(now)
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    targetDay = targetDay,
                    targetDate = targetDate,
                    status = "Recherche de votre position…",
                    usingTomorrowPreview = false,
                )
            }
            try {
                val location = if (keepLocation) {
                    _state.value.location ?: withContext(Dispatchers.IO) { locationHelper.currentLocation() }
                } else {
                    withContext(Dispatchers.IO) { locationHelper.currentLocation() }
                }
                val autoMatch = locator.find(location)
                val massif = if (_state.value.manualMassif) {
                    _state.value.selectedMassif ?: autoMatch.massif
                } else {
                    autoMatch.massif
                }
                val match = if (!_state.value.manualMassif) autoMatch else {
                    MassifMatch(massif, inside = autoMatch.inside && autoMatch.massif.code == massif.code, autoMatch.distanceKm)
                }
                _state.update {
                    it.copy(
                        location = location,
                        match = match,
                        selectedMassif = massif,
                        status = "Téléchargement du BERA ${massif.title}…",
                    )
                }

                val loaded = withContext(Dispatchers.IO) { loadBulletin(targetDate, targetDay, massif.code) }
                val weather = withContext(Dispatchers.IO) {
                    runCatching { weatherRepository.forecast(location, targetDate) }.getOrNull()
                }
                val cacheTime = Instant.ofEpochMilli(loaded.bundleTime)
                    .atZone(ZoneId.of("Europe/Paris"))
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

                refreshStoredCatalog()
                _state.update {
                    it.copy(
                        loading = false,
                        bulletin = loaded.bulletin,
                        localWeather = weather,
                        fromCache = !loaded.fromNetwork,
                        cacheLabel = "Bulletin conservé en mémoire, mis à jour le $cacheTime",
                        usingTomorrowPreview = loaded.preview,
                        status = when {
                            loaded.preview -> "Après 17h : aperçu de demain à partir de la tendance J+2, le bulletin de demain n'est pas encore disponible."
                            targetDay == TargetDay.TOMORROW -> "Après 17h : informations pour demain."
                            else -> "Informations pour la journée en cours."
                        },
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Impossible de charger le BERA.",
                        status = "Échec du chargement.",
                    )
                }
            }
        }
    }

    private fun prefetchFrancePack() {
        viewModelScope.launch(Dispatchers.IO) {
            beraRepository.purgeOlderThan(7)
            if (!NetworkMonitor.isOnline(getApplication())) {
                DailySyncScheduler.scheduleRetryInOneHour(getApplication())
                refreshStoredCatalog()
                return@launch
            }
            runCatching { beraRepository.downloadFrancePack() }
                .onFailure { DailySyncScheduler.scheduleRetryInOneHour(getApplication()) }
            refreshStoredCatalog()
        }
    }

    private fun refreshStoredCatalog() {
        val dates = beraRepository.cachedDates()
        val selected = _state.value.mapDate?.takeIf { it in dates } ?: dates.firstOrNull()
        _state.update {
            it.copy(
                storedDates = dates,
                mapDate = selected,
                syncLabel = if (dates.isEmpty()) {
                    "Aucun bulletin stocké. Synchro automatique à 18h, nouvel essai toutes les heures hors ligne."
                } else {
                    "${dates.size} jour(s) de BERA France conservé(s) localement."
                },
            )
        }
        if (selected != null) loadMapRisks(selected)
    }

    private fun loadMapRisks(date: String) {
        val bundle = beraRepository.cached(date) ?: return
        val risks = BeraParser.parseAll(bundle.xml).associate { it.massifId to it.risk.riskMax }
        _state.update { it.copy(mapRisks = risks, mapDate = date) }
    }

    private data class LoadedBulletin(
        val bulletin: BeraBulletin,
        val fromNetwork: Boolean,
        val bundleTime: Long,
        val preview: Boolean,
    )

    private fun loadBulletin(targetDate: LocalDate, targetDay: TargetDay, massifId: Int): LoadedBulletin {
        return try {
            val (bundle, fromNetwork) = beraRepository.loadPreferringNetwork(targetDate)
            val bulletin = BeraParser.parseForMassif(bundle.xml, massifId)
                ?: error("Aucun BERA trouvé pour ce massif.")
            LoadedBulletin(bulletin, fromNetwork, bundle.downloadedAtEpochMs, preview = false)
        } catch (error: Exception) {
            if (targetDay != TargetDay.TOMORROW) throw error
            val today = targetDate.minusDays(1)
            val (bundle, fromNetwork) = beraRepository.loadPreferringNetwork(today)
            val bulletin = BeraParser.parseForMassif(bundle.xml, massifId)
                ?: error("Aucun BERA trouvé pour ce massif.")
            LoadedBulletin(bulletin, fromNetwork, bundle.downloadedAtEpochMs, preview = true)
        }
    }
}
