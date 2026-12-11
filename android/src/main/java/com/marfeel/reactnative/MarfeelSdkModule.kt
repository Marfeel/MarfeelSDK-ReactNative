package com.marfeel.reactnative

import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.ReadableArray
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.ReadableType
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.bridge.Arguments
import com.marfeel.compass.cdp.Cdp
import com.marfeel.compass.cdp.model.CdpConsent
import com.marfeel.compass.cdp.model.CdpConsentDefinition
import com.marfeel.compass.cdp.model.CdpConsentQuery
import com.marfeel.compass.cdp.model.CdpConsentRecordResponse
import com.marfeel.compass.cdp.model.CdpConsentRef
import com.marfeel.compass.cdp.model.CdpConsentStatus
import com.marfeel.compass.cdp.model.CdpData
import com.marfeel.compass.cdp.model.MeterNotFoundError
import com.marfeel.compass.cdp.model.MeterState
import com.marfeel.compass.core.model.compass.ConversionOptions
import com.marfeel.compass.core.model.compass.ConversionScope
import com.marfeel.compass.core.model.compass.UserType
import com.marfeel.compass.core.model.multimedia.Event
import com.marfeel.compass.core.model.multimedia.MultimediaMetadata
import com.marfeel.compass.core.model.multimedia.Type
import com.marfeel.compass.experiences.Experiences
import com.marfeel.compass.experiences.Recirculation
import com.marfeel.compass.experiences.model.Experience
import com.marfeel.compass.experiences.model.ExperienceFamily
import com.marfeel.compass.experiences.model.ExperienceType
import com.marfeel.compass.experiences.model.RecirculationLink
import com.marfeel.compass.newsletter.Newsletters
import com.marfeel.compass.newsletter.model.Newsletter
import com.marfeel.compass.newsletter.model.NewsletterConsent
import com.marfeel.compass.newsletter.model.NewsletterException
import com.marfeel.compass.tracker.CompassTracking
import com.marfeel.compass.tracker.multimedia.MultimediaTracking
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

@ReactModule(name = MarfeelSdkModule.NAME)
class MarfeelSdkModule(private val reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    companion object {
        const val NAME = "MarfeelSdk"
        private const val TAG = "MarfeelSdk"
    }

    override fun getName(): String = NAME

    private val mainHandler = Handler(Looper.getMainLooper())
    private val experienceCache = ConcurrentHashMap<String, Experience>()
    private val experiencesScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private inline fun runOnMainThread(crossinline block: () -> Unit) {
        mainHandler.post {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "Error: ${e.message}", e)
            }
        }
    }

    @ReactMethod
    fun initialize(accountId: String, pageTechnology: Int?, enableCdp: Boolean) {
        runOnMainThread {
            val context = reactContext.applicationContext
            if (pageTechnology != null) {
                CompassTracking.initialize(context, accountId, pageTechnology, enableCdp)
            } else {
                CompassTracking.initialize(context, accountId, enableCdp = enableCdp)
            }
        }
    }

    @ReactMethod
    fun trackNewPage(url: String, rs: String?) {
        runOnMainThread {
            CompassTracking.getInstance().trackNewPage(url, rs)
        }
    }

    @ReactMethod
    fun trackScreen(screen: String, rs: String?) {
        runOnMainThread {
            CompassTracking.getInstance().trackScreen(screen, rs)
        }
    }

    @ReactMethod
    fun updateScrollPercentage(percentage: Int) {
        runOnMainThread {
            CompassTracking.getInstance().updateScrollPercentage(percentage)
        }
    }

    @ReactMethod
    fun stopTracking() {
        runOnMainThread {
            CompassTracking.getInstance().stopTracking()
            experienceCache.clear()
        }
    }

    @ReactMethod
    fun setLandingPage(landingPage: String) {
        runOnMainThread { CompassTracking.getInstance().setLandingPage(landingPage) }
    }

    @ReactMethod
    fun setSiteUserId(userId: String) {
        runOnMainThread { CompassTracking.getInstance().setSiteUserId(userId) }
    }

    @ReactMethod
    fun getUserId(promise: Promise) {
        mainHandler.post {
            try {
                val userId = CompassTracking.getInstance().getUserId()
                promise.resolve(userId)
            } catch (e: Exception) {
                promise.reject("ERROR", e.message)
            }
        }
    }

    @ReactMethod
    fun getSessionId(promise: Promise) {
        mainHandler.post {
            try {
                val sessionId = CompassTracking.getInstance().getSessionId()
                promise.resolve(sessionId)
            } catch (e: Exception) {
                promise.reject("ERROR", e.message)
            }
        }
    }

    @ReactMethod
    fun setUserType(userType: Int) {
        runOnMainThread {
            val type = when (userType) {
                0, 1 -> UserType.Anonymous
                2 -> UserType.Logged
                3 -> UserType.Paid
                else -> UserType.Custom(userType)
            }
            CompassTracking.getInstance().setUserType(type)
        }
    }

    @ReactMethod
    fun getRFV(promise: Promise) {
        mainHandler.post {
            try {
                CompassTracking.getInstance().getRFV { rfv ->
                    promise.resolve(rfv)
                }
            } catch (e: Exception) {
                promise.reject("ERROR", e.message)
            }
        }
    }

    @ReactMethod
    fun setPageVar(name: String, value: String) {
        runOnMainThread { CompassTracking.getInstance().setPageVar(name, value) }
    }

    @ReactMethod
    fun setPageMetric(name: String, value: Int) {
        runOnMainThread { CompassTracking.getInstance().setPageMetric(name, value) }
    }

    @ReactMethod
    fun setSessionVar(name: String, value: String) {
        runOnMainThread { CompassTracking.getInstance().setSessionVar(name, value) }
    }

    @ReactMethod
    fun setUserVar(name: String, value: String) {
        runOnMainThread { CompassTracking.getInstance().setUserVar(name, value) }
    }

    @ReactMethod
    fun addUserSegment(segment: String) {
        runOnMainThread { CompassTracking.getInstance().addUserSegment(segment) }
    }

    @ReactMethod
    fun setUserSegments(segments: ReadableArray) {
        runOnMainThread {
            val list = mutableListOf<String>()
            for (i in 0 until segments.size()) {
                segments.getString(i)?.let { list.add(it) }
            }
            CompassTracking.getInstance().setUserSegments(list)
        }
    }

    @ReactMethod
    fun removeUserSegment(segment: String) {
        runOnMainThread { CompassTracking.getInstance().removeUserSegment(segment) }
    }

    @ReactMethod
    fun clearUserSegments() {
        runOnMainThread { CompassTracking.getInstance().clearUserSegments() }
    }

    @ReactMethod
    fun trackConversion(
        conversion: String,
        initiator: String?,
        id: String?,
        value: String?,
        meta: ReadableMap?,
        scope: String?
    ) {
        runOnMainThread {
            val metaMap = meta?.let {
                val map = mutableMapOf<String, String>()
                val iterator = it.keySetIterator()
                while (iterator.hasNextKey()) {
                    val key = iterator.nextKey()
                    it.getString(key)?.let { v -> map[key] = v }
                }
                map
            }

            val conversionScope = when (scope) {
                "user" -> ConversionScope.User
                "session" -> ConversionScope.Session
                "page" -> ConversionScope.Page
                else -> null
            }

            if (initiator == null && id == null && value == null && metaMap == null && conversionScope == null) {
                CompassTracking.getInstance().trackConversion(conversion)
            } else {
                CompassTracking.getInstance().trackConversion(
                    conversion,
                    ConversionOptions(
                        initiator = initiator,
                        id = id,
                        value = value,
                        meta = metaMap,
                        scope = conversionScope
                    )
                )
            }
        }
    }

    @ReactMethod
    fun setConsent(hasConsent: Boolean) {
        runOnMainThread { CompassTracking.getInstance().setUserConsent(hasConsent) }
    }

    @ReactMethod
    fun resetUser(promise: Promise) {
        mainHandler.post {
            try {
                CompassTracking.getInstance().resetUser { promise.resolve(null) }
            } catch (e: Exception) {
                promise.reject("RESET_USER", e.message, e)
            }
        }
    }

    @ReactMethod
    fun getUserSegments(promise: Promise) {
        try {
            promise.resolve(toStringArray(CompassTracking.getInstance().getUserSegments()))
        } catch (e: Exception) {
            promise.reject("GET_USER_SEGMENTS", e.message, e)
        }
    }

    @ReactMethod
    fun getUserSegmentsAsync(promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(toStringArray(CompassTracking.getInstance().getUserSegmentsAsync()))
            } catch (e: Exception) {
                promise.reject("GET_USER_SEGMENTS", e.message, e)
            }
        }
    }

    @ReactMethod
    fun getUserVars(promise: Promise) {
        try {
            promise.resolve(toStringMap(CompassTracking.getInstance().getUserVars()))
        } catch (e: Exception) {
            promise.reject("GET_USER_VARS", e.message, e)
        }
    }

    @ReactMethod
    fun getUserVarsAsync(promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(toStringMap(CompassTracking.getInstance().getUserVarsAsync()))
            } catch (e: Exception) {
                promise.reject("GET_USER_VARS", e.message, e)
            }
        }
    }

    @ReactMethod
    fun initializeMultimediaItem(
        id: String,
        provider: String,
        providerId: String,
        type: String,
        metadataJson: String
    ) {
        runOnMainThread {
            val mediaType = if (type == "audio") Type.AUDIO else Type.VIDEO
            val json = JSONObject(metadataJson)
            val metadata = MultimediaMetadata(
                isLive = if (json.has("isLive")) json.getBoolean("isLive") else false,
                title = if (json.has("title")) json.getString("title") else null,
                description = if (json.has("description")) json.getString("description") else null,
                url = if (json.has("url")) json.getString("url") else null,
                thumbnail = if (json.has("thumbnail")) json.getString("thumbnail") else null,
                authors = if (json.has("authors")) json.getString("authors") else null,
                publishTime = if (json.has("publishTime")) json.getLong("publishTime") else null,
                duration = if (json.has("duration")) json.getInt("duration") else null
            )
            MultimediaTracking.getInstance().initializeItem(id, provider, providerId, mediaType, metadata)
        }
    }

    @ReactMethod
    fun registerMultimediaEvent(id: String, event: String, eventTime: Int) {
        val mediaEvent = when (event) {
            "play" -> Event.PLAY
            "pause" -> Event.PAUSE
            "end" -> Event.END
            "updateCurrentTime" -> Event.UPDATE_CURRENT_TIME
            "adPlay" -> Event.AD_PLAY
            "mute" -> Event.MUTE
            "unmute" -> Event.UNMUTE
            "fullscreen" -> Event.FULL_SCREEN
            "backscreen" -> Event.BACK_SCREEN
            "enterViewport" -> Event.ENTER_VIEWPORT
            "leaveViewport" -> Event.LEAVE_VIEWPORT
            else -> return
        }
        runOnMainThread { MultimediaTracking.getInstance().registerEvent(id, mediaEvent, eventTime) }
    }

    // region Recirculation

    @ReactMethod
    fun recirculationTrackEligible(name: String, links: ReadableArray) {
        val list = links.toLinks()
        runOnMainThread { Recirculation.getInstance().trackEligible(name, list) }
    }

    @ReactMethod
    fun recirculationTrackImpression(name: String, links: ReadableArray) {
        val list = links.toLinks()
        runOnMainThread { Recirculation.getInstance().trackImpression(name, list) }
    }

    @ReactMethod
    fun recirculationTrackClick(name: String, link: ReadableMap) {
        val l = link.toLink()
        runOnMainThread { Recirculation.getInstance().trackClick(name, l) }
    }

    // endregion

    // region Experiences

    @ReactMethod
    fun experiencesAddTargeting(key: String, value: String) {
        runOnMainThread { Experiences.getInstance().addTargeting(key, value) }
    }

    @ReactMethod
    fun experiencesFetch(
        filterByType: String?,
        filterByFamily: String?,
        resolve: Boolean,
        url: String?,
        promise: Promise
    ) {
        experiencesScope.launch {
            try {
                val typeFilter = filterByType?.let { ExperienceType.fromKey(it) }
                val familyFilter = filterByFamily?.let { ExperienceFamily.fromKey(it) }
                val list = Experiences.getInstance().fetchExperiences(
                    filterByType = typeFilter,
                    filterByFamily = familyFilter,
                    resolve = resolve,
                    url = url
                )
                list.forEach { experienceCache[it.id] = it }
                promise.resolve(serializeExperiences(list))
            } catch (e: Exception) {
                promise.reject("EXPERIENCES_FETCH", e.message, e)
            }
        }
    }

    @ReactMethod
    fun experiencesResolveContent(experienceId: String, promise: Promise) {
        val exp = experienceCache[experienceId]
        if (exp == null) {
            promise.resolve(null)
            return
        }
        experiencesScope.launch {
            try {
                promise.resolve(exp.resolve())
            } catch (e: Exception) {
                promise.reject("EXPERIENCES_RESOLVE", e.message, e)
            }
        }
    }

    @ReactMethod
    fun experiencesTrackEligible(experienceId: String, links: ReadableArray) {
        val exp = experienceCache[experienceId] ?: return
        val list = links.toLinks()
        runOnMainThread { Experiences.getInstance().trackEligible(exp, list) }
    }

    @ReactMethod
    fun experiencesTrackImpression(experienceId: String, links: ReadableArray) {
        val exp = experienceCache[experienceId] ?: return
        val list = links.toLinks()
        runOnMainThread { Experiences.getInstance().trackImpression(exp, list) }
    }

    @ReactMethod
    fun experiencesTrackClick(experienceId: String, link: ReadableMap) {
        val exp = experienceCache[experienceId] ?: return
        val l = link.toLink()
        runOnMainThread { Experiences.getInstance().trackClick(exp, l) }
    }

    @ReactMethod
    fun experiencesTrackClose(experienceId: String) {
        val exp = experienceCache[experienceId] ?: return
        runOnMainThread { Experiences.getInstance().trackClose(exp) }
    }

    @ReactMethod
    fun experiencesClearFrequencyCaps() {
        runOnMainThread { Experiences.getInstance().clearFrequencyCaps() }
    }

    @ReactMethod
    fun experiencesGetFrequencyCapCounts(experienceId: String, promise: Promise) {
        try {
            val counts = Experiences.getInstance().getFrequencyCapCounts(experienceId)
            val map = Arguments.createMap()
            counts.forEach { (k, v) -> map.putDouble(k, v.toDouble()) }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("EXPERIENCES_FREQ_COUNTS", e.message, e)
        }
    }

    @ReactMethod
    fun experiencesGetFrequencyCapConfig(promise: Promise) {
        try {
            val config = Experiences.getInstance().getFrequencyCapConfig()
            val map = Arguments.createMap()
            config.forEach { (k, v) ->
                val arr = Arguments.createArray()
                v.forEach { arr.pushString(it) }
                map.putArray(k, arr)
            }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("EXPERIENCES_FREQ_CONFIG", e.message, e)
        }
    }

    @ReactMethod
    fun experiencesClearReadEditorials() {
        runOnMainThread { Experiences.getInstance().clearReadEditorials() }
    }

    @ReactMethod
    fun experiencesGetReadEditorials(promise: Promise) {
        try {
            val ids = Experiences.getInstance().getReadEditorials()
            val arr = Arguments.createArray()
            ids.forEach { arr.pushString(it) }
            promise.resolve(arr)
        } catch (e: Exception) {
            promise.reject("EXPERIENCES_READ_EDITORIALS", e.message, e)
        }
    }

    @ReactMethod
    fun experiencesGetExperimentAssignments(promise: Promise) {
        try {
            val assignments = Experiences.getInstance().getExperimentAssignments()
            val map = Arguments.createMap()
            assignments.forEach { (k, v) -> map.putString(k, v) }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("EXPERIENCES_EXPERIMENTS", e.message, e)
        }
    }

    @ReactMethod
    fun experiencesSetExperimentAssignment(groupId: String, variantId: String) {
        runOnMainThread {
            Experiences.getInstance().setExperimentAssignment(groupId, variantId)
        }
    }

    @ReactMethod
    fun experiencesClearExperimentAssignments() {
        runOnMainThread { Experiences.getInstance().clearExperimentAssignments() }
    }

    // endregion

    // region CDP

    @ReactMethod
    fun cdpSetIdentity(type: String, value: String, isDeterministic: Boolean, promise: Promise) {
        experiencesScope.launch {
            try {
                Cdp.getInstance().setIdentity(type, value, isDeterministic)
                promise.resolve(null)
            } catch (e: IllegalArgumentException) {
                promise.reject("CDP_SET_IDENTITY_INVALID", e.message, e)
            } catch (e: Exception) {
                promise.reject("CDP_SET_IDENTITY", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpDeleteIdentity(type: String, value: String?, promise: Promise) {
        experiencesScope.launch {
            try {
                Cdp.getInstance().deleteIdentity(type, value)
                promise.resolve(null)
            } catch (e: IllegalArgumentException) {
                promise.reject("CDP_DELETE_IDENTITY_INVALID", e.message, e)
            } catch (e: Exception) {
                promise.reject("CDP_DELETE_IDENTITY", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpGetUserProfile(promise: Promise) {
        try {
            promise.resolve(serializeCdpData(Cdp.getInstance().getUserProfile()))
        } catch (e: Exception) {
            promise.reject("CDP_GET_USER_PROFILE", e.message, e)
        }
    }

    @ReactMethod
    fun cdpGetMasterId(promise: Promise) {
        try {
            promise.resolve(Cdp.getInstance().getMasterId())
        } catch (e: Exception) {
            promise.reject("CDP_GET_MASTER_ID", e.message, e)
        }
    }

    @ReactMethod
    fun cdpTrackConsent(decisionJson: String, promise: Promise) {
        experiencesScope.launch {
            try {
                val decision = parseConsentDecision(decisionJson)
                val result = Cdp.getInstance().trackConsent(decision)
                promise.resolve(result?.let { serializeConsentRecord(it) })
            } catch (e: Exception) {
                promise.reject("CDP_TRACK_CONSENT", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpGetConsent(consentId: String, versionId: String?, promise: Promise) {
        experiencesScope.launch {
            try {
                val definition = Cdp.getInstance().getConsent(CdpConsentRef(consentId, versionId))
                promise.resolve(definition?.let { serializeConsentDefinition(it) })
            } catch (e: Exception) {
                promise.reject("CDP_GET_CONSENT", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpHasConsent(consentId: String, versionId: String?, email: String?, promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(Cdp.getInstance().hasConsent(CdpConsentQuery(consentId, versionId, email)))
            } catch (e: Exception) {
                promise.reject("CDP_HAS_CONSENT", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpListServerSegments(promise: Promise) {
        try {
            promise.resolve(toStringArray(Cdp.getInstance().listServerSegments()))
        } catch (e: Exception) {
            promise.reject("CDP_SERVER_SEGMENTS", e.message, e)
        }
    }

    @ReactMethod
    fun cdpGetServerSegments(promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(toStringArray(Cdp.getInstance().getServerSegments()))
            } catch (e: Exception) {
                promise.reject("CDP_SERVER_SEGMENTS", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpListServerProperties(promise: Promise) {
        try {
            promise.resolve(toStringMap(Cdp.getInstance().listServerProperties()))
        } catch (e: Exception) {
            promise.reject("CDP_SERVER_PROPERTIES", e.message, e)
        }
    }

    @ReactMethod
    fun cdpGetServerProperties(promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(toStringMap(Cdp.getInstance().getServerProperties()))
            } catch (e: Exception) {
                promise.reject("CDP_SERVER_PROPERTIES", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpHashEmail(email: String, promise: Promise) {
        try {
            promise.resolve(Cdp.getInstance().hashEmail(email))
        } catch (e: Exception) {
            promise.reject("CDP_HASH", e.message, e)
        }
    }

    @ReactMethod
    fun cdpHashPhone(phone: String, promise: Promise) {
        try {
            promise.resolve(Cdp.getInstance().hashPhone(phone))
        } catch (e: Exception) {
            promise.reject("CDP_HASH", e.message, e)
        }
    }

    @ReactMethod
    fun cdpAddSegment(segment: String) {
        Cdp.getInstance().addCdpSegment(segment)
    }

    @ReactMethod
    fun cdpRemoveSegment(segment: String) {
        Cdp.getInstance().removeCdpSegment(segment)
    }

    @ReactMethod
    fun cdpSetSegments(segments: ReadableArray) {
        val list = mutableListOf<String>()
        for (i in 0 until segments.size()) {
            segments.getString(i)?.let { list.add(it) }
        }
        Cdp.getInstance().setCdpSegments(list)
    }

    @ReactMethod
    fun cdpClearSegments() {
        Cdp.getInstance().clearCdpSegments()
    }

    @ReactMethod
    fun cdpGetSegments(promise: Promise) {
        try {
            val arr = Arguments.createArray()
            Cdp.getInstance().getCdpSegments().forEach { arr.pushString(it) }
            promise.resolve(arr)
        } catch (e: Exception) {
            promise.reject("CDP_GET_SEGMENTS", e.message, e)
        }
    }

    @ReactMethod
    fun cdpGetMeterSnapshot(promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(serializeMeters(Cdp.getInstance().getMeterSnapshot()))
            } catch (e: Exception) {
                promise.reject("CDP_METER_SNAPSHOT", e.message, e)
            }
        }
    }

    @ReactMethod
    fun cdpGetMeter(name: String, promise: Promise) {
        try {
            promise.resolve(serializeMeter(Cdp.getInstance().getMeter(name)))
        } catch (e: Exception) {
            promise.reject("CDP_GET_METER", e.message, e)
        }
    }

    @ReactMethod
    fun cdpListMeters(promise: Promise) {
        try {
            promise.resolve(serializeMeters(Cdp.getInstance().listMeters()))
        } catch (e: Exception) {
            promise.reject("CDP_LIST_METERS", e.message, e)
        }
    }

    @ReactMethod
    fun cdpIncrementMeter(name: String, promise: Promise) {
        experiencesScope.launch {
            try {
                promise.resolve(serializeMeter(Cdp.getInstance().incrementMeter(name)))
            } catch (e: MeterNotFoundError) {
                promise.reject("METER_NOT_FOUND", e.message, e)
            } catch (e: Exception) {
                promise.reject("CDP_INCREMENT_METER", e.message, e)
            }
        }
    }

    // endregion

    // region Newsletters

    @ReactMethod
    fun newslettersGetNewsletters(promise: Promise) = newsletterCall(promise) {
        val arr = JSONArray()
        Newsletters.getInstance().getNewsletters().forEach { arr.put(newsletterToJson(it)) }
        arr.toString()
    }

    @ReactMethod
    fun newslettersGetSampleEdition(id: String, promise: Promise) = newsletterCall(promise) {
        Newsletters.getInstance().getSampleEdition(id)
    }

    @ReactMethod
    fun newslettersSubscribe(newsletterIds: ReadableArray, email: String, consents: ReadableArray, promise: Promise) {
        newsletterCall(promise) {
            // Inside the call, and by type: a value of another type is left out, as on iOS, and does not throw.
            val ids = (0 until newsletterIds.size()).mapNotNull { index ->
                if (newsletterIds.getType(index) == ReadableType.String) newsletterIds.getString(index) else null
            }
            val accepted = (0 until consents.size()).mapNotNull { index ->
                val consent = if (consents.getType(index) == ReadableType.Map) consents.getMap(index) else null
                val id = consent?.stringOrNull("id") ?: return@mapNotNull null
                val versionId = consent.stringOrNull("versionId") ?: return@mapNotNull null
                NewsletterConsent(id = id, versionId = versionId)
            }
            val arr = JSONArray()
            Newsletters.getInstance().subscribe(ids, email, accepted).forEach {
                arr.put(JSONObject().put("id", it.id).put("status", it.status))
            }
            arr.toString()
        }
    }

    /**
     * A failure rejects with the code NEWSLETTER_ERROR, followed by `_<status>` when the server
     * answered. The TS wrapper reads the status from the code.
     */
    private fun newsletterCall(promise: Promise, block: suspend () -> String) {
        experiencesScope.launch {
            try {
                promise.resolve(block())
            } catch (e: NewsletterException) {
                promise.reject(e.status?.let { "NEWSLETTER_ERROR_$it" } ?: "NEWSLETTER_ERROR", e.message, e)
            } catch (e: Exception) {
                promise.reject("NEWSLETTER_ERROR", e.message ?: e.javaClass.simpleName, e)
            }
        }
    }

    private fun ReadableMap.stringOrNull(key: String): String? =
        if (hasKey(key) && getType(key) == ReadableType.String) getString(key) else null

    private fun newsletterToJson(newsletter: Newsletter): JSONObject =
        JSONObject()
            .put("id", newsletter.id)
            .put("name", newsletter.name)
            .put("slug", newsletter.slug ?: JSONObject.NULL)
            .put("description", newsletter.description ?: JSONObject.NULL)
            .put("image", newsletter.image ?: JSONObject.NULL)
            .put("tags", JSONArray(newsletter.tags))
            .put("schedule", newsletter.schedule?.let { JSONObject.wrap(it) } ?: JSONObject.NULL)
            .put("timezone", newsletter.timezone ?: JSONObject.NULL)
            .put("brand", newsletter.brand ?: JSONObject.NULL)
            .put("category", newsletter.category ?: JSONObject.NULL)
            .put("subscribersOnly", newsletter.subscribersOnly)
            .put("state", newsletter.state ?: JSONObject.NULL)

    // endregion

    // region Bridge helpers

    private fun ReadableArray.toLinks(): List<RecirculationLink> {
        val out = mutableListOf<RecirculationLink>()
        for (i in 0 until size()) {
            val item = if (!isNull(i)) getMap(i) else null
            item?.let { out.add(it.toLink()) }
        }
        return out
    }

    private fun ReadableMap.toLink(): RecirculationLink {
        val url = if (hasKey("url") && !isNull("url")) getString("url") ?: "" else ""
        val position = if (hasKey("position") && !isNull("position")) getInt("position") else 0
        return RecirculationLink(url = url, position = position)
    }

    private val isoDateFormat by lazy {
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }

    private fun toStringArray(items: List<String>) = Arguments.createArray().apply { items.forEach { pushString(it) } }

    private fun toStringMap(items: Map<String, String>) = Arguments.createMap().apply { items.forEach { (k, v) -> putString(k, v) } }

    private fun parseConsentDecision(json: String): CdpConsent {
        val o = JSONObject(json)
        val metadata = o.optJSONObject("metadata")?.let { m ->
            val map = mutableMapOf<String, String>()
            m.keys().forEach { key -> map[key] = m.get(key).toString() }
            map
        }
        return CdpConsent(
            consentId = o.getString("consentId"),
            versionId = o.getString("versionId"),
            status = if (o.optString("status") == "rejected") CdpConsentStatus.REJECTED else CdpConsentStatus.ACCEPTED,
            metadata = metadata,
            email = if (o.isNull("email")) null else o.optString("email").ifEmpty { null }
        )
    }

    private fun serializeConsentRecord(r: CdpConsentRecordResponse): String {
        val o = JSONObject()
        o.put("masterId", r.masterId?.ifEmpty { null } ?: JSONObject.NULL)
        o.put("consentId", r.consentId ?: JSONObject.NULL)
        o.put("consentVersionId", r.consentVersionId ?: JSONObject.NULL)
        o.put("status", r.status ?: JSONObject.NULL)
        o.put("recorded", r.recorded)
        o.put("stored", r.stored)
        return o.toString()
    }

    private fun serializeConsentDefinition(d: CdpConsentDefinition): String {
        val o = JSONObject()
        o.put("consentId", d.consentId)
        o.put("name", d.name)
        o.put("purpose", d.purpose ?: JSONObject.NULL)
        o.put("mandatory", d.mandatory)
        o.put("acceptMethod", d.acceptMethod)
        o.put("showPolicy", d.showPolicy.wireValue)
        o.put(
            "version",
            d.version?.let { v ->
                JSONObject()
                    .put("versionId", v.versionId)
                    .put("label", v.label)
                    .put("date", v.date ?: JSONObject.NULL)
                    .put("displayPrompt", v.displayPrompt ?: JSONObject.NULL)
                    .put("errorMessage", v.errorMessage ?: JSONObject.NULL)
                    .put("metadata", JSONObject(v.metadata))
            } ?: JSONObject.NULL
        )
        return o.toString()
    }

    private fun serializeCdpData(data: CdpData): String {
        val o = JSONObject()
        o.put("masterId", data.masterId ?: JSONObject.NULL)
        o.put("identityFresh", data.identityFresh)
        o.put(
            "rfv",
            data.rfv?.let {
                JSONObject()
                    .put("rfv", it.rfv)
                    .put("r", it.r)
                    .put("f", it.f)
                    .put("v", it.v)
            } ?: JSONObject.NULL
        )
        o.put("cohorts", JSONArray(data.cohorts))
        return o.toString()
    }

    private fun serializeMeters(meters: List<MeterState>): String {
        val arr = JSONArray()
        meters.forEach { arr.put(meterToJson(it)) }
        return arr.toString()
    }

    private fun serializeMeter(meter: MeterState?): String? =
        meter?.let { meterToJson(it).toString() }

    private fun meterToJson(meter: MeterState): JSONObject {
        val o = JSONObject()
        o.put("name", meter.name)
        o.put("count", meter.count)
        meter.threshold?.let { o.put("threshold", it) }
        meter.reached?.let { o.put("reached", it) }
        meter.remaining?.let { o.put("remaining", it) }
        meter.startedAt?.let { o.put("startedAt", isoDateFormat.format(it)) }
        meter.expiresAt?.let { o.put("expiresAt", isoDateFormat.format(it)) }
        o.put(
            "window",
            JSONObject()
                .put("duration", meter.window.duration)
                .put("period", meter.window.period)
                .put("tz", meter.window.tz)
        )
        return o
    }

    private fun serializeExperiences(experiences: List<Experience>): String {
        val arr = JSONArray()
        experiences.forEach { e ->
            val o = JSONObject()
            o.put("id", e.id)
            o.put("name", e.name)
            o.put("type", e.type.key)
            o.put("family", e.family?.key ?: JSONObject.NULL)
            o.put("placement", e.placement ?: JSONObject.NULL)
            o.put("contentUrl", e.contentUrl ?: JSONObject.NULL)
            o.put("contentType", e.contentType.key)
            o.put("features", e.features?.let { JSONObject(it) } ?: JSONObject.NULL)
            o.put("strategy", e.strategy ?: JSONObject.NULL)
            o.put(
                "selectors",
                e.selectors?.let { sels ->
                    JSONArray().apply {
                        sels.forEach {
                            put(
                                JSONObject()
                                    .put("selector", it.selector)
                                    .put("strategy", it.strategy)
                            )
                        }
                    }
                } ?: JSONObject.NULL
            )
            o.put(
                "filters",
                e.filters?.let { fs ->
                    JSONArray().apply {
                        fs.forEach {
                            put(
                                JSONObject()
                                    .put("key", it.key)
                                    .put("operator", it.operator)
                                    .put("values", JSONArray(it.values))
                            )
                        }
                    }
                } ?: JSONObject.NULL
            )
            o.put("rawJson", JSONObject(e.rawJson))
            o.put("resolvedContent", e.resolvedContent ?: JSONObject.NULL)
            o.put(
                "experimentation",
                e.experimentation?.let {
                    JSONObject().put("isControl", it.isControl).put("name", it.name)
                } ?: JSONObject.NULL
            )
            arr.put(o)
        }
        return arr.toString()
    }

    // endregion
}
