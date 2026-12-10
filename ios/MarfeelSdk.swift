import Foundation
import MarfeelSDK_iOS
import React

@objc(MarfeelSdk)
class MarfeelSdk: NSObject {

    private var experienceCache: [String: Experience] = [:]
    private let cacheQueue = DispatchQueue(
        label: "com.marfeel.rn.expcache",
        attributes: .concurrent
    )

    @objc func initialize(_ accountId: String, pageTechnology: NSNumber?, enableCdp: Bool) {
        let accountIdInt = Int(accountId) ?? 0
        if let tech = pageTechnology?.intValue, tech > 0 {
            CompassTracker.initialize(accountId: accountIdInt, pageTechnology: tech, enableCdp: enableCdp)
        } else {
            CompassTracker.initialize(accountId: accountIdInt, enableCdp: enableCdp)
        }
    }

    @objc func trackNewPage(_ url: String, rs: String?) {
        guard let pageUrl = URL(string: url) else { return }
        CompassTracker.shared.trackNewPage(url: pageUrl, rs: rs)
    }

    @objc func trackScreen(_ screen: String, rs: String?) {
        CompassTracker.shared.trackScreen(screen, rs: rs)
    }

    @objc func updateScrollPercentage(_ percentage: Float) {
        CompassTracker.shared.updateScrollPercentage(percentage)
    }

    @objc func stopTracking() {
        CompassTracker.shared.stopTracking()
        cacheQueue.async(flags: .barrier) { [weak self] in
            self?.experienceCache.removeAll()
        }
    }

    @objc func setLandingPage(_ landingPage: String) {
        CompassTracker.shared.setLandingPage(landingPage)
    }

    @objc func setSiteUserId(_ userId: String) {
        CompassTracker.shared.setSiteUserId(userId)
    }

    @objc func getUserId(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        let userId = CompassTracker.shared.getUserId()
        resolve(userId)
    }

    @objc func getSessionId(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        let sessionId = CompassTracker.shared.getSessionId()
        resolve(sessionId)
    }

    @objc func setUserType(_ userType: Int) {
        let type: UserType
        switch userType {
        case 0, 1: type = .anonymous
        case 2: type = .logged
        case 3: type = .paid
        default: type = .custom(userType)
        }
        CompassTracker.shared.setUserType(type)
    }

    @objc func getRFV(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        CompassTracker.shared.getRFV { rfv in
            if let rfv = rfv {
                let json: [String: Any] = [
                    "rfv": rfv.rfv,
                    "r": rfv.r,
                    "f": rfv.f,
                    "v": rfv.v
                ]
                if let data = try? JSONSerialization.data(withJSONObject: json),
                   let jsonString = String(data: data, encoding: .utf8) {
                    resolve(jsonString)
                } else {
                    resolve(nil)
                }
            } else {
                resolve(nil)
            }
        }
    }

    @objc func setPageVar(_ name: String, value: String) {
        CompassTracker.shared.setPageVar(name: name, value: value)
    }

    @objc func setPageMetric(_ name: String, value: Int) {
        CompassTracker.shared.setPageMetric(name: name, value: value)
    }

    @objc func setSessionVar(_ name: String, value: String) {
        CompassTracker.shared.setSessionVar(name: name, value: value)
    }

    @objc func setUserVar(_ name: String, value: String) {
        CompassTracker.shared.setUserVar(name: name, value: value)
    }

    @objc func addUserSegment(_ segment: String) {
        CompassTracker.shared.addUserSegment(segment)
    }

    @objc func setUserSegments(_ segments: [String]) {
        CompassTracker.shared.setUserSegments(segments)
    }

    @objc func removeUserSegment(_ segment: String) {
        CompassTracker.shared.removeUserSegment(segment)
    }

    @objc func clearUserSegments() {
        CompassTracker.shared.clearUserSegments()
    }

    @objc func trackConversion(_ conversion: String, initiator: String?, id: String?, value: String?, meta: [String: String]?, scope: String?) {
        let conversionScope: ConversionScope?
        switch scope {
        case "user": conversionScope = .user
        case "session": conversionScope = .session
        case "page": conversionScope = .page
        default: conversionScope = nil
        }

        if initiator == nil && id == nil && value == nil && meta == nil && conversionScope == nil {
            CompassTracker.shared.trackConversion(conversion: conversion)
        } else {
            let options = ConversionOptions(
                initiator: initiator,
                id: id,
                value: value,
                meta: meta,
                scope: conversionScope
            )
            CompassTracker.shared.trackConversion(conversion: conversion, options: options)
        }
    }

    @objc func setConsent(_ hasConsent: Bool) {
        CompassTracker.shared.setConsent(hasConsent)
    }

    @objc func resetUser(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        CompassTracker.shared.resetUser { resolve(nil) }
    }

    @objc func getUserSegments(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(CompassTracker.shared.getUserSegments())
    }

    @objc func getUserSegmentsAsync(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        CompassTracker.shared.getUserSegments { resolve($0) }
    }

    @objc func getUserVars(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(CompassTracker.shared.getUserVars())
    }

    @objc func getUserVarsAsync(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        CompassTracker.shared.getUserVars { resolve($0) }
    }

    @objc func initializeMultimediaItem(_ id: String, provider: String, providerId: String, type: String, metadata: String) {
        let mediaType: MarfeelSDK_iOS.`Type` = type == "audio" ? .AUDIO : .VIDEO

        var multimediaMetadata = MultimediaMetadata()
        if let data = metadata.data(using: .utf8),
           let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            multimediaMetadata = MultimediaMetadata(
                isLive: json["isLive"] as? Bool ?? false,
                title: json["title"] as? String,
                description: json["description"] as? String,
                url: (json["url"] as? String).flatMap { URL(string: $0) },
                thumbnail: (json["thumbnail"] as? String).flatMap { URL(string: $0) },
                authors: json["authors"] as? String,
                publishTime: (json["publishTime"] as? Int64).flatMap { Date(timeIntervalSince1970: TimeInterval($0) / 1000) },
                duration: json["duration"] as? Int
            )
        }

        CompassTrackerMultimedia.shared.initializeItem(
            id: id,
            provider: provider,
            providerId: providerId,
            type: mediaType,
            metadata: multimediaMetadata
        )
    }

    @objc func registerMultimediaEvent(_ id: String, event: String, eventTime: Int) {
        let mediaEvent: Event
        switch event {
        case "play": mediaEvent = .PLAY
        case "pause": mediaEvent = .PAUSE
        case "end": mediaEvent = .END
        case "updateCurrentTime": mediaEvent = .UPDATE_CURRENT_TIME
        case "adPlay": mediaEvent = .AD_PLAY
        case "mute": mediaEvent = .MUTE
        case "unmute": mediaEvent = .UNMUTE
        case "fullscreen": mediaEvent = .FULL_SCREEN
        case "backscreen": mediaEvent = .BACK_SCREEN
        case "enterViewport": mediaEvent = .ENTER_VIEWPORT
        case "leaveViewport": mediaEvent = .LEAVE_VIEWPORT
        default: return
        }

        CompassTrackerMultimedia.shared.registerEvent(id: id, event: mediaEvent, eventTime: eventTime)
    }

    // MARK: - Recirculation

    @objc func recirculationTrackEligible(_ name: String, links: NSArray) {
        Recirculation.shared.trackEligible(name: name, links: Self.toLinks(links))
    }

    @objc func recirculationTrackImpression(_ name: String, links: NSArray) {
        Recirculation.shared.trackImpression(name: name, links: Self.toLinks(links))
    }

    @objc func recirculationTrackClick(_ name: String, link: NSDictionary) {
        Recirculation.shared.trackClick(name: name, link: Self.toLink(link))
    }

    // MARK: - Experiences

    @objc func experiencesAddTargeting(_ key: String, value: String) {
        Experiences.shared.addTargeting(key: key, value: value)
    }

    @objc func experiencesFetch(
        _ filterByType: String?,
        filterByFamily: String?,
        resolve: Bool,
        url: String?,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        let typeFilter = filterByType.flatMap { ExperienceType(rawValue: $0) }
        let familyFilter: ExperienceFamily? = filterByFamily.flatMap { Self.familyFromServerKey[$0] }

        Experiences.shared.fetchExperiences(
            filterByType: typeFilter,
            filterByFamily: familyFilter,
            resolve: resolve,
            url: url
        ) { [weak self] experiences in
            self?.cache(experiences)
            resolver(Self.serialize(experiences))
        }
    }

    @objc func experiencesResolveContent(
        _ experienceId: String,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        guard let exp = cached(experienceId) else {
            resolver(NSNull())
            return
        }
        exp.resolve { content in
            resolver(content ?? NSNull())
        }
    }

    @objc func experiencesTrackEligible(_ experienceId: String, links: NSArray) {
        guard let exp = cached(experienceId) else { return }
        Experiences.shared.trackEligible(experience: exp, links: Self.toLinks(links))
    }

    @objc func experiencesTrackImpression(_ experienceId: String, links: NSArray) {
        guard let exp = cached(experienceId) else { return }
        Experiences.shared.trackImpression(experience: exp, links: Self.toLinks(links))
    }

    @objc func experiencesTrackClick(_ experienceId: String, link: NSDictionary) {
        guard let exp = cached(experienceId) else { return }
        Experiences.shared.trackClick(experience: exp, link: Self.toLink(link))
    }

    @objc func experiencesTrackClose(_ experienceId: String) {
        guard let exp = cached(experienceId) else { return }
        Experiences.shared.trackClose(experience: exp)
    }

    @objc func experiencesClearFrequencyCaps() {
        Experiences.shared.clearFrequencyCaps()
    }

    @objc func experiencesGetFrequencyCapCounts(
        _ experienceId: String,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        resolver(Experiences.shared.getFrequencyCapCounts(experienceId: experienceId))
    }

    @objc func experiencesGetFrequencyCapConfig(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        resolver(Experiences.shared.getFrequencyCapConfig())
    }

    @objc func experiencesClearReadEditorials() {
        Experiences.shared.clearReadEditorials()
    }

    @objc func experiencesGetReadEditorials(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        resolver(Experiences.shared.getReadEditorials())
    }

    @objc func experiencesGetExperimentAssignments(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        resolver(Experiences.shared.getExperimentAssignments())
    }

    @objc func experiencesSetExperimentAssignment(_ groupId: String, variantId: String) {
        Experiences.shared.setExperimentAssignment(groupId: groupId, variantId: variantId)
    }

    @objc func experiencesClearExperimentAssignments() {
        Experiences.shared.clearExperimentAssignments()
    }

    // MARK: - CDP

    @objc func cdpSetIdentity(_ type: String, value: String, isDeterministic: Bool, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        guard !type.isEmpty, !value.isEmpty else {
            reject("CDP_SET_IDENTITY_INVALID", "Cdp.setIdentity: type and value are required", nil)
            return
        }
        Cdp.shared.setIdentity(type: type, value: value, isDeterministic: isDeterministic) { resolve(nil) }
    }

    @objc func cdpDeleteIdentity(_ type: String, value: String?, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        guard !type.isEmpty else {
            reject("CDP_DELETE_IDENTITY_INVALID", "Cdp.deleteIdentity: type is required", nil)
            return
        }
        Cdp.shared.deleteIdentity(type: type, value: value) { resolve(nil) }
    }

    @objc func cdpGetUserProfile(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Self.serialize(Cdp.shared.getUserProfile()))
    }

    @objc func cdpGetMasterId(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.getMasterId() ?? NSNull())
    }

    @objc func cdpTrackConsent(_ decisionJson: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        guard let decision = Self.parseConsentDecision(decisionJson) else {
            reject("CDP_TRACK_CONSENT", "invalid consent decision", nil)
            return
        }
        Cdp.shared.trackConsent(decision) { result in
            resolve(result.map { Self.serialize($0) } ?? NSNull())
        }
    }

    @objc func cdpGetConsent(_ consentId: String, versionId: String?, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.getConsent(CdpConsentRef(consentId: consentId, versionId: versionId)) { definition in
            resolve(definition.map { Self.serialize($0) } ?? NSNull())
        }
    }

    @objc func cdpHasConsent(_ consentId: String, versionId: String?, email: String?, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.hasConsent(CdpConsentQuery(consentId: consentId, versionId: versionId, email: email)) { resolve($0) }
    }

    @objc func cdpListServerSegments(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.listServerSegments())
    }

    @objc func cdpGetServerSegments(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.getServerSegments { resolve($0) }
    }

    @objc func cdpListServerProperties(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.listServerProperties())
    }

    @objc func cdpGetServerProperties(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.getServerProperties { resolve($0) }
    }

    @objc func cdpHashEmail(_ email: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.hashEmail(email))
    }

    @objc func cdpHashPhone(_ phone: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.hashPhone(phone))
    }

    @objc func cdpAddSegment(_ segment: String) {
        Cdp.shared.addCdpSegment(segment)
    }

    @objc func cdpRemoveSegment(_ segment: String) {
        Cdp.shared.removeCdpSegment(segment)
    }

    @objc func cdpSetSegments(_ segments: [String]) {
        Cdp.shared.setCdpSegments(segments)
    }

    @objc func cdpClearSegments() {
        Cdp.shared.clearCdpSegments()
    }

    @objc func cdpGetSegments(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Cdp.shared.getCdpSegments())
    }

    @objc func cdpGetMeterSnapshot(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.getMeterSnapshot { meters in
            resolve(Self.serialize(meters))
        }
    }

    @objc func cdpGetMeter(_ name: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        resolve(Self.serialize(Cdp.shared.getMeter(name)) ?? NSNull())
    }

    @objc func cdpListMeters(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        resolve(Self.serialize(Cdp.shared.listMeters()))
    }

    @objc func cdpIncrementMeter(_ name: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        Cdp.shared.incrementMeter(name) { result in
            switch result {
            case .success(let meter):
                resolve(Self.serialize(meter) ?? NSNull())
            case .failure(let error):
                if let notFound = error as? MeterNotFoundError {
                    reject("METER_NOT_FOUND", "meter_not_found: \(notFound.meterName)", error)
                } else {
                    reject("CDP_INCREMENT_METER", error.localizedDescription, error)
                }
            }
        }
    }

    // MARK: - Newsletters

    @objc func newslettersGetNewsletters(_ resolve: @escaping RCTPromiseResolveBlock, reject: @escaping RCTPromiseRejectBlock) {
        Newsletters.shared.getNewsletters { result in
            Self.answerNewsletter(result, resolve, reject) { newsletters in
                Self.jsonString(newsletters.map(Self.newsletterDict), fallback: "[]")
            }
        }
    }

    @objc func newslettersGetSampleEdition(_ id: String, resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        Newsletters.shared.getSampleEdition(id: id) { result in
            Self.answerNewsletter(result, resolve, reject) { $0 }
        }
    }

    @objc func newslettersSubscribe(_ newsletterIds: [String], email: String, consents: [[String: Any]], resolver resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
        let accepted: [NewsletterConsent] = consents.compactMap {
            guard let id = $0["id"] as? String, let versionId = $0["versionId"] as? String else { return nil }
            return NewsletterConsent(id: id, versionId: versionId)
        }
        Newsletters.shared.subscribe(newsletterIds: newsletterIds, email: email, consents: accepted) { result in
            Self.answerNewsletter(result, resolve, reject) { results in
                Self.jsonString(results.map { ["id": $0.id, "status": $0.status] }, fallback: "[]")
            }
        }
    }

    /// A failure rejects with the code NEWSLETTER_ERROR, followed by `_<status>` when the server
    /// answered. The TS wrapper reads the status from the code.
    private static func answerNewsletter<T>(
        _ result: Result<T, NewsletterError>,
        _ resolve: RCTPromiseResolveBlock,
        _ reject: RCTPromiseRejectBlock,
        _ encode: (T) -> String
    ) {
        switch result {
        case .success(let value):
            resolve(encode(value))
        case .failure(let error):
            reject(error.status.map { "NEWSLETTER_ERROR_\($0)" } ?? "NEWSLETTER_ERROR", error.message, error)
        }
    }

    private static func newsletterDict(_ newsletter: Newsletter) -> [String: Any] {
        return [
            "id": newsletter.id,
            "name": newsletter.name,
            "slug": newsletter.slug ?? NSNull(),
            "description": newsletter.description ?? NSNull(),
            "image": newsletter.image ?? NSNull(),
            "tags": newsletter.tags,
            "schedule": newsletter.schedule ?? NSNull(),
            "timezone": newsletter.timezone ?? NSNull(),
            "brand": newsletter.brand ?? NSNull(),
            "category": newsletter.category ?? NSNull(),
            "subscribersOnly": newsletter.subscribersOnly,
            "state": newsletter.state ?? NSNull(),
        ]
    }

    // MARK: - Cache

    private func cache(_ experiences: [Experience]) {
        cacheQueue.async(flags: .barrier) { [weak self] in
            for e in experiences { self?.experienceCache[e.id] = e }
        }
    }

    private func cached(_ id: String) -> Experience? {
        cacheQueue.sync { experienceCache[id] }
    }

    // MARK: - Bridge helpers

    private static func toLinks(_ array: NSArray) -> [RecirculationLink] {
        return array.compactMap { item in
            guard let dict = item as? NSDictionary else { return nil }
            return toLink(dict)
        }
    }

    private static func toLink(_ dict: NSDictionary) -> RecirculationLink {
        let url = dict["url"] as? String ?? ""
        let position = (dict["position"] as? NSNumber)?.intValue ?? 0
        return RecirculationLink(url: url, position: position)
    }

    private static let isoDateFormatter: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter
    }()

    private static func serialize(_ data: CdpData) -> String {
        let rfvValue: Any
        if let rfv = data.rfv {
            rfvValue = ["rfv": rfv.rfv, "r": rfv.r, "f": rfv.f, "v": rfv.v]
        } else {
            rfvValue = NSNull()
        }
        let dict: [String: Any] = [
            "masterId": data.masterId ?? NSNull(),
            "rfv": rfvValue,
            "cohorts": data.cohorts,
            "identityFresh": data.identityFresh,
        ]
        guard let json = try? JSONSerialization.data(withJSONObject: dict, options: []),
              let s = String(data: json, encoding: .utf8) else {
            return "{\"masterId\":null,\"rfv\":null,\"cohorts\":[],\"identityFresh\":false}"
        }
        return s
    }

    private static func parseConsentDecision(_ json: String) -> CdpConsent? {
        guard let data = json.data(using: .utf8),
              let o = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let consentId = o["consentId"] as? String,
              let versionId = o["versionId"] as? String else { return nil }
        let metadata = (o["metadata"] as? [String: Any]).map { raw -> [String: String] in
            var out: [String: String] = [:]
            for (key, value) in raw { out[key] = (value as? String) ?? String(describing: value) }
            return out
        }
        return CdpConsent(
            consentId: consentId,
            versionId: versionId,
            status: (o["status"] as? String) == "rejected" ? .rejected : .accepted,
            metadata: metadata,
            email: (o["email"] as? String).flatMap { $0.isEmpty ? nil : $0 }
        )
    }

    private static func jsonString(_ object: Any, fallback: String) -> String {
        guard let data = try? JSONSerialization.data(withJSONObject: object, options: []),
              let s = String(data: data, encoding: .utf8) else { return fallback }
        return s
    }

    private static func serialize(_ record: CdpConsentRecordResponse) -> String {
        let dict: [String: Any] = [
            "masterId": record.masterId.flatMap { $0.isEmpty ? nil : $0 } ?? NSNull(),
            "consentId": record.consentId ?? NSNull(),
            "consentVersionId": record.consentVersionId ?? NSNull(),
            "status": record.status ?? NSNull(),
            "recorded": record.recorded,
            "stored": record.stored,
        ]
        return jsonString(dict, fallback: "{\"recorded\":false,\"stored\":false}")
    }

    private static func serialize(_ definition: CdpConsentDefinition) -> String {
        let version: Any = definition.version.map { v -> [String: Any] in
            [
                "versionId": v.versionId,
                "label": v.label,
                "date": v.date ?? NSNull(),
                "displayPrompt": v.displayPrompt ?? NSNull(),
                "errorMessage": v.errorMessage ?? NSNull(),
                "metadata": v.metadata,
            ]
        } ?? NSNull()
        let dict: [String: Any] = [
            "consentId": definition.consentId,
            "name": definition.name,
            "purpose": definition.purpose ?? NSNull(),
            "mandatory": definition.mandatory,
            "acceptMethod": definition.acceptMethod,
            "showPolicy": definition.showPolicy.rawValue,
            "version": version,
        ]
        return jsonString(dict, fallback: "{}")
    }

    private static func meterDict(_ meter: MeterState) -> [String: Any] {
        var dict: [String: Any] = [
            "name": meter.name,
            "count": meter.count,
            "window": [
                "duration": meter.window.duration,
                "period": meter.window.period,
                "tz": meter.window.tz,
            ],
        ]
        if let threshold = meter.threshold { dict["threshold"] = threshold }
        if let reached = meter.reached { dict["reached"] = reached }
        if let remaining = meter.remaining { dict["remaining"] = remaining }
        if let startedAt = meter.startedAt { dict["startedAt"] = isoDateFormatter.string(from: startedAt) }
        if let expiresAt = meter.expiresAt { dict["expiresAt"] = isoDateFormatter.string(from: expiresAt) }
        return dict
    }

    private static func serialize(_ meters: [MeterState]) -> String {
        let array = meters.map { meterDict($0) }
        guard let json = try? JSONSerialization.data(withJSONObject: array, options: []),
              let s = String(data: json, encoding: .utf8) else {
            return "[]"
        }
        return s
    }

    private static func serialize(_ meter: MeterState?) -> String? {
        guard let meter = meter else { return nil }
        guard let json = try? JSONSerialization.data(withJSONObject: meterDict(meter), options: []),
              let s = String(data: json, encoding: .utf8) else {
            return nil
        }
        return s
    }

    private static func serialize(_ experiences: [Experience]) -> String {
        let array: [[String: Any]] = experiences.map { e in
            let familyValue: Any = e.family.map { familyKey($0) } ?? NSNull()
            let placementValue: Any = e.placement ?? NSNull()
            let contentUrlValue: Any = e.contentUrl ?? NSNull()
            let strategyValue: Any = e.strategy ?? NSNull()
            let resolvedContentValue: Any = e.resolvedContent ?? NSNull()

            let featuresValue: Any
            if let f = e.features, JSONSerialization.isValidJSONObject(f) {
                featuresValue = f
            } else {
                featuresValue = NSNull()
            }

            let rawJsonValue: Any
            if JSONSerialization.isValidJSONObject(e.rawJson) {
                rawJsonValue = e.rawJson
            } else {
                rawJsonValue = [String: Any]()
            }

            let selectorsValue: Any = e.selectors.map { sels in
                sels.map { ["selector": $0.selector, "strategy": $0.strategy] }
            } ?? NSNull()

            let experimentationValue: Any = e.experimentation.map {
                ["isControl": $0.isControl, "name": $0.name] as [String: Any]
            } ?? NSNull()

            let filtersValue: Any = e.filters.map { fs in
                fs.map { ["key": $0.key, "operator": $0.operator.key, "values": $0.values] as [String: Any] }
            } ?? NSNull()

            return [
                "id": e.id,
                "name": e.name,
                "type": e.type.rawValue,
                "family": familyValue,
                "placement": placementValue,
                "contentUrl": contentUrlValue,
                "contentType": contentTypeKey(e.contentType),
                "features": featuresValue,
                "strategy": strategyValue,
                "selectors": selectorsValue,
                "filters": filtersValue,
                "rawJson": rawJsonValue,
                "resolvedContent": resolvedContentValue,
                "experimentation": experimentationValue,
            ]
        }
        guard let data = try? JSONSerialization.data(withJSONObject: array, options: []),
              let s = String(data: data, encoding: .utf8) else {
            return "[]"
        }
        return s
    }

    private static let familyToServerKey: [ExperienceFamily: String] = [
        .twitter: "twitterexperience",
        .facebook: "facebookexperience",
        .youtube: "youtubeexperience",
        .recommender: "recommenderexperience",
        .telegram: "telegramexperience",
        .gathering: "gatheringexperience",
        .affiliate: "affiliateexperience",
        .podcast: "podcastexperience",
        .experimentation: "experimentsexperience",
        .widget: "widgetexperience",
        .marfeelPass: "passexperience",
        .script: "scriptexperience",
        .paywall: "paywallexperience",
        .marfeelSocial: "marfeelsocial",
        .unknown: "unknown",
    ]

    private static func familyKey(_ family: ExperienceFamily) -> String {
        return familyToServerKey[family] ?? "unknown"
    }

    private static let familyFromServerKey: [String: ExperienceFamily] = Dictionary(
        uniqueKeysWithValues: familyToServerKey.map { ($0.value, $0.key) }
    )

    private static let contentTypeToServerKey: [ExperienceContentType: String] = [
        .textHTML: "TextHTML",
        .json: "Json",
        .amp: "AMP",
        .widgetProvider: "WidgetProvider",
        .adServer: "AdServer",
        .container: "Container",
        .unknown: "Unknown",
    ]

    private static func contentTypeKey(_ ct: ExperienceContentType) -> String {
        return contentTypeToServerKey[ct] ?? "Unknown"
    }
}
