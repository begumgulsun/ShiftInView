package com.shiftinview.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

class ShiftInViewApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ShiftInViewAppearance.apply(this)
        if (FirebaseApp.getApps(this).isEmpty()) {
            val projectId = getString(R.string.shiftinview_firebase_project_id).trim()
            val appId = getString(R.string.shiftinview_firebase_app_id).trim()
            val apiKey = getString(R.string.shiftinview_firebase_api_key).trim()
            val senderId = getString(R.string.shiftinview_firebase_sender_id).trim()
            val storageBucket = getString(R.string.shiftinview_firebase_storage_bucket).trim()
            val configured = projectId.isNotBlank() && appId.isNotBlank() && apiKey.isNotBlank() && senderId.isNotBlank()
            val options = if (configured) {
                FirebaseOptions.Builder()
                    .setApplicationId(appId)
                    .setApiKey(apiKey)
                    .setProjectId(projectId)
                    .setGcmSenderId(senderId)
                    .apply { if (storageBucket.isNotBlank()) setStorageBucket(storageBucket) }
                    .build()
            } else {
                FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:shiftinviewpreview")
                    .setApiKey("preview-only-not-a-production-key")
                    .setProjectId("shiftinview-preview")
                    .setGcmSenderId("000000000000")
                    .build()
            }
            FirebaseApp.initializeApp(this, options)
        }
        if (ShiftInViewSession.isPreview()) ShiftInViewPreviewData.prepare()
    }
}

/**
 * Closed pre-release preview data. All names and stories below are fictional.
 * The preview deliberately keeps Firestore offline so the Android project can be inspected
 * without a production Firebase project or real users.
 */
object ShiftInViewPreviewData {
    private const val PREFS = "shiftinview_preview"
    fun prepare() {
        val db = ShiftInViewFirebase.db
        db.disableNetwork()
        seed(db)
    }

    private fun seed(db: FirebaseFirestore) {
        val now = System.currentTimeMillis()
        val developments = listOf(
            PreviewDevelopment("nebula-edge", "NebulaCore reveals an on-device multimodal model", "NebulaCore says its fictional Edge One model can process text, image and audio locally on supported devices.", "NebulaCore Research", "AI", listOf("NebulaCore", "Edge AI"), 91.0, 4, "New model"),
            PreviewDevelopment("atlas-chips", "AtlasForge previews a lower-power accelerator", "The fictional Atlas A3 accelerator targets inference workloads with a lower stated power envelope than its prior prototype.", "AtlasForge Engineering", "Chips", listOf("AtlasForge", "Accelerators"), 86.0, 3, "Hardware"),
            PreviewDevelopment("qubit-river", "QubitRiver publishes a new error-correction milestone", "A fictional research team reports longer logical-qubit stability in a controlled laboratory experiment.", "QubitRiver Lab", "Quantum", listOf("QubitRiver", "Quantum computing"), 88.0, 5, "Research"),
            PreviewDevelopment("lumen-agent", "LumenStack introduces task-specific software agents", "The fictional platform separates planning, tool use and verification into auditable stages for enterprise workflows.", "LumenStack", "AI", listOf("LumenStack", "AI agents"), 82.0, 3, "Product launch"),
            PreviewDevelopment("orbit-security", "OrbitMesh adds passkey-first workspace access", "The fictional collaboration platform makes passkeys the default sign-in method for newly created workspaces.", "OrbitMesh Security", "Security", listOf("OrbitMesh", "Passkeys"), 79.0, 2, "Security"),
            PreviewDevelopment("vector-robotics", "VectorHarbor demos a warehouse robotics update", "A fictional robotics stack combines local navigation with a remote fleet scheduler and adds human-readable incident traces.", "VectorHarbor Robotics", "Robotics", listOf("VectorHarbor", "Humanoid robotics"), 84.0, 4, "Robotics"),
            PreviewDevelopment("northstar-cloud", "Northstar Cloud announces carbon-aware batch scheduling", "The fictional cloud service can defer eligible batch jobs within user-set windows based on regional grid signals.", "Northstar Cloud", "Cloud", listOf("Northstar Cloud", "Sustainable computing"), 75.0, 3, "Cloud"),
            PreviewDevelopment("prism-display", "PrismArc shows a higher-efficiency micro-display", "A fictional display prototype improves brightness per watt while keeping the same panel footprint.", "PrismArc Labs", "Devices", listOf("PrismArc", "Displays"), 72.0, 2, "Prototype"),
            PreviewDevelopment("aurelia-orbit", "Aurelia Space tests autonomous rendezvous software", "A fictional orbital-services company reports a successful hardware-in-the-loop rendezvous test with a fault-recovery sequence.", "Aurelia Spaceflight", "Space", listOf("Aurelia Space", "Autonomous spacecraft"), 83.0, 4, "Space"),
            PreviewDevelopment("helix-bio", "HelixWorks releases a protein-design benchmark suite", "A fictional biotech lab publishes an open benchmark for comparing protein-design systems across stability and synthesis constraints.", "HelixWorks Research", "Biotech", listOf("HelixWorks", "Protein design"), 81.0, 4, "Research"),
            PreviewDevelopment("terra-grid", "TerraLoop pilots grid-aware EV charging", "A fictional energy-software pilot shifts flexible charging windows using local grid congestion and user departure constraints.", "TerraLoop Energy", "Climate Tech", listOf("TerraLoop", "EV charging"), 77.0, 3, "Climate"),
            PreviewDevelopment("forge-open", "ForgeKit moves its agent runtime to an open governance model", "A fictional developer platform separates stewardship from commercial hosting and publishes a public compatibility roadmap.", "ForgeKit Foundation", "Open Source", listOf("ForgeKit", "Developer tools"), 80.0, 5, "Open source"),
            PreviewDevelopment("horizon-glass", "HorizonGlass previews lighter mixed-reality optics", "A fictional optics team shows a thinner waveguide stack while keeping the same target field of view.", "HorizonGlass Labs", "XR", listOf("HorizonGlass", "Mixed reality"), 74.0, 2, "Prototype"),
            PreviewDevelopment("delta-data", "DeltaLakehouse adds verifiable data-lineage checkpoints", "A fictional data platform signs pipeline checkpoints so teams can audit which inputs reached a production model or dashboard.", "DeltaLakehouse", "Data", listOf("DeltaLakehouse", "Data lineage"), 78.0, 3, "Data infrastructure"),
            PreviewDevelopment("motion-autonomy", "MotionArc opens a city-scale autonomy safety dataset", "A fictional mobility lab publishes edge-case driving sequences with scenario labels and intervention traces for research use.", "MotionArc Lab", "Mobility", listOf("MotionArc", "Autonomous vehicles"), 85.0, 5, "Research"),
            PreviewDevelopment("sable-startup", "SableCompute raises a seed round for local AI tooling", "A fictional startup says it will use the round to expand privacy-preserving developer tools for running smaller models on laptops.", "SableCompute", "Startups", listOf("SableCompute", "Local AI"), 69.0, 2, "Funding"),
            PreviewDevelopment("arc-memory", "ArcMemory demonstrates stacked memory for edge accelerators", "A fictional packaging prototype targets higher memory bandwidth without pushing the accelerator into data-center power envelopes.", "ArcMemory Systems", "Chips", listOf("ArcMemory", "Advanced packaging"), 83.0, 4, "Hardware"),
            PreviewDevelopment("cobalt-browser", "Cobalt Browser adds local phishing-page analysis", "A fictional browser update uses a small on-device model to flag suspicious page structure before credentials are entered.", "Cobalt Browser", "Security", listOf("Cobalt", "Phishing protection"), 76.0, 3, "Security"),
            PreviewDevelopment("fieldbot-hands", "FieldBot shows a tactile manipulation hand for service robots", "A fictional robotics team combines low-cost tactile sensing with recovery policies for slips and uncertain grasps.", "FieldBot Robotics", "Robotics", listOf("FieldBot", "Robot manipulation"), 87.0, 5, "Robotics"),
            PreviewDevelopment("solace-battery", "Solace Materials reports a faster-cycle solid-state battery prototype", "A fictional materials team reports improved cycle retention under a higher charging rate and publishes the test conditions.", "Solace Materials", "Climate Tech", listOf("Solace Materials", "Batteries"), 82.0, 4, "Research")
        )
        developments.forEachIndexed { index, item ->
            val articleId = "preview-article-${index + 1}"
            val updated = Timestamp(java.util.Date(now - index * 3_600_000L))
            db.collection("articles").document(articleId).set(mapOf(
                "title" to item.title,
                "summary" to item.summary,
                "sourceName" to item.source,
                "sourceType" to if (index % 3 == 0) "primary" else "secondary",
                "sourceCountry" to listOf("United States", "Germany", "United Kingdom", "Canada", "Singapore", "Netherlands", "Sweden", "Japan", "France", "Switzerland", "Spain", "Finland", "South Korea", "Türkiye")[index % 14],
                "coverageRole" to "supporting", "aiGeneratedSummary" to (index == 6),
                "sourceUrl" to "https://example.invalid/shiftinview/${item.id}",
                "canonicalUrl" to "https://example.invalid/shiftinview/${item.id}",
                "topics" to listOf(item.topic),
                "entities" to item.entities,
                "publishedAt" to updated,
                "clusterId" to item.id,
                "authorUid" to "",
                "importanceScore" to item.signal,
                "eventType" to item.eventType,
                "imageUrl" to previewImageUrl(item.topic)
            ))
            db.collection("articleInsights").document(articleId).set(mapOf(
                "whatHappened" to item.summary,
                "whyItMatters" to when (item.topic) {
                    "AI" -> "The fictional change could shift which workflows stay on-device and how teams design latency, privacy and verification trade-offs."
                    "Security" -> "A default authentication change can alter both account-takeover risk and the recovery experience for ordinary users."
                    "Quantum" -> "Longer logical stability would matter if the result remains reproducible as systems scale beyond the controlled experiment."
                    else -> "The development may change engineering trade-offs, adoption timing or operating cost if the reported gains persist."
                },
                "whatChanges" to "This preview does not claim a market outcome. It highlights the concrete product or research assumption that changed in the fictional source material.",
                "whatToWatchNext" to "Look for independent confirmation, implementation details, reproducibility and evidence that the change survives real-world constraints.",
                "evidenceArticleIds" to listOf(articleId),
                "confidence" to 0.72,
                "generatedBy" to "fictional-preview-grounded"
            ))
            db.collection("storyClusters").document(item.id).set(mapOf(
                "title" to item.title,
                "summary" to item.summary,
                "canonicalArticleId" to articleId,
                "articleIds" to listOf(articleId),
                "sourceNames" to listOf(item.source),
                "sourceCount" to item.sourceCount.toLong(),
                "topics" to listOf(item.topic),
                "entities" to item.entities,
                "primarySourceAvailable" to (index % 3 == 0),
                "eventType" to item.eventType,
                "agreementStatus" to if (item.sourceCount >= 4) "supported" else "developing",
                "agreementNote" to "Fictional pre-release preview data.",
                "signalScore" to item.signal,
                "updatedAt" to updated,
                "cohesionScore" to 0.83,
                "needsReview" to false,
                "materialityScore" to (item.signal / 100.0),
                "materialChangeCount" to if (index < 3) 1L else 0L,
                "lastMaterialChangeAt" to if (index < 3) updated else null,
                "lastMaterialChangeSummary" to if (index < 3) "A meaningful fictional update was added to this development." else "",
                "lastMaterialChangeKinds" to if (index < 3) listOf("new evidence") else emptyList<String>(),
                "independentReportingChains" to item.sourceCount.toLong(),
                "communityStats" to mapOf(
                    "saveCount" to (24L - index),
                    "commentCount" to if (index == 0) 1L else 0L,
                    "publicShareCount" to if (index == 0 || index == 4) 1L else 0L,
                    "reactionCount" to (18L - index).coerceAtLeast(2L),
                    "assessmentCount" to (14L - index).coerceAtLeast(3L),
                    "importanceAvg" to (4.7 - index * 0.08).coerceAtLeast(3.8),
                    "credibilityAvg" to (4.5 - index * 0.06).coerceAtLeast(3.7),
                    "assessmentImportanceSum" to ((14L - index).coerceAtLeast(3L) * (4.7 - index * 0.08).coerceAtLeast(3.8)),
                    "assessmentCredibilitySum" to ((14L - index).coerceAtLeast(3L) * (4.5 - index * 0.06).coerceAtLeast(3.7))
                )
            ))
            if (index < 4) {
                db.document("users/${ShiftInViewSession.PREVIEW_UID}/savedDevelopments/${item.id}").set(mapOf(
                    "clusterId" to item.id,
                    "title" to item.title,
                    "eventType" to item.eventType,
                    "signalScore" to item.signal,
                    "savedAt" to updated,
                    "lastMaterialChangeAt" to if (index < 3) updated else Timestamp(0, 0),
                    "lastMaterialChangeSummary" to if (index < 3) "A meaningful fictional update was added to this development." else "",
                    "lastMaterialChangeKinds" to if (index < 3) listOf("new evidence") else emptyList<String>(),
                    "materialityScore" to item.signal / 100.0,
                    "topics" to listOf(item.topic),
                    "entities" to item.entities,
                    "note" to if (index == 0) "Compare this with the next on-device model update." else ""
                ))
            }
            if (index < 5) {
                db.document("users/${ShiftInViewSession.PREVIEW_UID}/viewHistory/${item.id}").set(mapOf(
                    "clusterId" to item.id,
                    "title" to item.title,
                    "eventType" to item.eventType,
                    "signalScore" to item.signal,
                    "lastViewedAt" to updated,
                    "viewCount" to (index + 1).toLong(),
                    "topics" to listOf(item.topic),
                    "entities" to item.entities
                ))
            }
        }
        listOf("AI" to 1.42, "Quantum" to 1.18, "Robotics" to 1.11, "Security" to 1.06).forEachIndexed { i, row ->
            db.collection("trends").document(row.first.lowercase()).set(mapOf(
                "displayName" to row.first,
                "status" to if (i == 0) "rising" else "steady",
                "current7d" to (20L - i * 2L),
                "previous7d" to (12L - i),
                "momentum" to row.second,
                "sourceDiversity" to (5L - i),
                "explanation" to "Fictional preview trend generated for closed pre-release inspection.",
                "persistenceStatus" to if (i == 0) "structural" else "steady",
                "persistenceScore" to (0.82 - i * 0.08),
                "persistenceActiveWeeks" to (8L - i),
                "persistenceExplanation" to "Fictional multi-week preview activity used only to exercise the persistence view.",
                "persistenceWeeklyCounts" to listOf(4L + i, 6L + i, 5L + i, 8L + i, 9L + i, 11L + i, 13L + i, 15L + i)
            ))
        }
        // Topic/entity timelines and privacy-safe co-reading relations make historical intelligence
        // surfaces visible in closed preview mode instead of leaving them as empty code paths.
        developments.take(12).forEachIndexed { index, item ->
            val labels = listOf("topic" to item.topic) + item.entities.take(2).map { "entity" to it }
            labels.forEach { (type, label) ->
                val timelineId = "${type}_${label.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}"
                db.document("timelines/$timelineId").set(mapOf("type" to type, "label" to label, "updatedAt" to Timestamp.now()))
                db.document("timelines/$timelineId/events/preview-${item.id}").set(mapOf(
                    "articleId" to "preview-article-${index + 1}", "clusterId" to item.id, "title" to item.title,
                    "sourceName" to item.source, "sourceType" to if (index % 3 == 0) "primary" else "secondary",
                    "eventType" to item.eventType, "publishedAt" to Timestamp(java.util.Date(now - index * 3_600_000L))
                ))
            }
        }
        val relatedPairs = listOf(
            "preview-article-1" to "preview-article-4",
            "preview-article-1" to "preview-article-3",
            "preview-article-5" to "preview-article-6"
        )
        relatedPairs.forEach { (from, to) ->
            db.document("articleRelations/$from/related/$to").set(mapOf(
                "rawCount" to 6L, "visibleCount" to 6L, "eligible" to true, "updatedAt" to Timestamp.now()
            ))
        }

        val profiles = listOf(
            mapOf("uid" to ShiftInViewSession.PREVIEW_UID, "displayName" to "Preview Reader", "handle" to "previewreader", "bio" to "Closed pre-release profile for interface inspection.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_preview", "role" to "Technology research", "location" to "Fictional preview", "interests" to listOf("AI", "Security", "Robotics"), "websiteUrl" to "https://example.invalid/preview", "githubUrl" to "https://github.com/example", "linkedinUrl" to "https://www.linkedin.com/in/example", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Technology intelligence", "AI systems"), "expertVerified" to false, "coverTheme" to "Technology intelligence", "followerCount" to 12L, "followingCount" to 8L, "publicShareCount" to 2L, "status" to "active"),
            mapOf("uid" to "preview-alex", "displayName" to "Alex Morgan", "handle" to "alexsystems", "bio" to "Tracks model deployment and infrastructure.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_alex", "role" to "AI infrastructure", "location" to "London", "interests" to listOf("AI", "Cloud"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("AI infrastructure", "Edge AI"), "expertVerified" to true, "coverTheme" to "AI infrastructure", "followerCount" to 31L, "followingCount" to 15L, "publicShareCount" to 1L, "status" to "active"),
            mapOf("uid" to "preview-mira", "displayName" to "Mira Chen", "handle" to "mirasec", "bio" to "Follows authentication and platform security.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_mira", "role" to "Security research", "location" to "Singapore", "interests" to listOf("Security", "Passkeys"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "https://www.linkedin.com/in/example", "allowFollow" to false, "discoverable" to true, "showFollowCounts" to false, "showContributionStats" to true, "expertiseAreas" to listOf("Authentication", "Platform security"), "expertVerified" to true, "coverTheme" to "Security", "followerCount" to 27L, "followingCount" to 19L, "publicShareCount" to 1L, "status" to "active"),
            mapOf("uid" to "preview-elena", "displayName" to "Elena Rossi", "handle" to "elenarobotics", "bio" to "Tracks humanoid robotics, manipulation and what survives outside demos.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_elena", "role" to "Robotics engineer", "location" to "Milan", "interests" to listOf("Robotics", "AI"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Robot manipulation", "Autonomy"), "expertVerified" to true, "coverTheme" to "Robotics", "followerCount" to 84L, "followingCount" to 41L, "publicShareCount" to 5L, "status" to "active"),
            mapOf("uid" to "preview-david", "displayName" to "David Park", "handle" to "siliconbrief", "bio" to "Semiconductors, accelerators and the engineering trade-offs behind AI infrastructure.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_david", "role" to "Semiconductor analyst", "location" to "Seoul", "interests" to listOf("Chips", "AI"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "https://www.linkedin.com/in/example", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Accelerators", "Semiconductors"), "expertVerified" to true, "coverTheme" to "Chips", "followerCount" to 112L, "followingCount" to 37L, "publicShareCount" to 7L, "status" to "active"),
            mapOf("uid" to "preview-aylin", "displayName" to "Aylin Demir", "handle" to "grecompute", "bio" to "Looks at cloud efficiency, sustainable computing and the operational details behind climate claims.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_aylin", "role" to "Cloud & sustainability", "location" to "Istanbul", "interests" to listOf("Cloud", "Sustainable computing"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Cloud operations", "Carbon-aware systems"), "expertVerified" to false, "coverTheme" to "Sustainable computing", "followerCount" to 46L, "followingCount" to 58L, "publicShareCount" to 4L, "status" to "active"),
            mapOf("uid" to "preview-jonas", "displayName" to "Jonas Weber", "handle" to "qubitnotes", "bio" to "Research-first notes on quantum error correction and reproducibility.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_jonas", "role" to "Quantum researcher", "location" to "Munich", "interests" to listOf("Quantum", "Quantum computing"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Error correction", "Quantum systems"), "expertVerified" to true, "coverTheme" to "Quantum", "followerCount" to 63L, "followingCount" to 29L, "publicShareCount" to 6L, "status" to "active"),
            mapOf("uid" to "preview-sofia", "displayName" to "Sofia Alvarez", "handle" to "productsignals", "bio" to "Connects product launches with adoption signals instead of announcement-day hype.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_sofia", "role" to "Technology product strategy", "location" to "Madrid", "interests" to listOf("Devices", "AI", "Startups"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Product strategy", "Adoption signals"), "expertVerified" to false, "coverTheme" to "Devices", "followerCount" to 71L, "followingCount" to 66L, "publicShareCount" to 8L, "status" to "active"),
            mapOf("uid" to "preview-noah", "displayName" to "Noah Williams", "handle" to "orbitalnotes", "bio" to "Space systems, autonomy and the engineering details behind orbital-service announcements.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_noah", "role" to "Space systems analyst", "location" to "Toronto", "interests" to listOf("Space", "Autonomy"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Orbital autonomy", "Space systems"), "expertVerified" to false, "coverTheme" to "Space", "followerCount" to 39L, "followingCount" to 24L, "publicShareCount" to 4L, "status" to "active"),
            mapOf("uid" to "preview-priya", "displayName" to "Priya Nair", "handle" to "biodesignlog", "bio" to "Tracks computational biology, protein design and whether benchmark gains survive wet-lab constraints.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_priya", "role" to "Computational biology", "location" to "Bengaluru", "interests" to listOf("Biotech", "AI"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Protein design", "Scientific benchmarks"), "expertVerified" to true, "coverTheme" to "Biotech", "followerCount" to 96L, "followingCount" to 52L, "publicShareCount" to 6L, "status" to "active"),
            mapOf("uid" to "preview-tomas", "displayName" to "Tomás Silva", "handle" to "opencodewatch", "bio" to "Open-source infrastructure, developer ecosystems and governance changes that alter adoption risk.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_tomas", "role" to "Developer ecosystem researcher", "location" to "Lisbon", "interests" to listOf("Open Source", "Developer tools"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Open-source governance", "Developer platforms"), "expertVerified" to false, "coverTheme" to "Open Source", "followerCount" to 58L, "followingCount" to 73L, "publicShareCount" to 9L, "status" to "active"),
            mapOf("uid" to "preview-hana", "displayName" to "Hana Lee", "handle" to "mobilitytrace", "bio" to "Studies autonomy datasets, safety cases and where mobility demos fail under messy real-world conditions.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_hana", "role" to "Autonomy safety researcher", "location" to "Tokyo", "interests" to listOf("Mobility", "Robotics"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Autonomy safety", "Dataset quality"), "expertVerified" to true, "coverTheme" to "Mobility", "followerCount" to 88L, "followingCount" to 44L, "publicShareCount" to 7L, "status" to "active"),
            mapOf("uid" to "preview-lucas", "displayName" to "Lucas Meyer", "handle" to "climatestack", "bio" to "Climate-tech hardware, batteries and grid software — with a bias toward measured operating data.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_lucas", "role" to "Climate-tech analyst", "location" to "Berlin", "interests" to listOf("Climate Tech", "Batteries", "Energy"), "websiteUrl" to "", "githubUrl" to "", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Battery systems", "Grid software"), "expertVerified" to false, "coverTheme" to "Climate Tech", "followerCount" to 67L, "followingCount" to 49L, "publicShareCount" to 5L, "status" to "active"),
            mapOf("uid" to "preview-maya", "displayName" to "Maya Brooks", "handle" to "datapathways", "bio" to "Data infrastructure and provenance: what changed, who can verify it and what quietly breaks downstream.", "avatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_maya", "role" to "Data infrastructure engineer", "location" to "San Francisco", "interests" to listOf("Data", "AI infrastructure"), "websiteUrl" to "", "githubUrl" to "https://github.com/example", "linkedinUrl" to "", "allowFollow" to true, "discoverable" to true, "showFollowCounts" to true, "showContributionStats" to true, "expertiseAreas" to listOf("Data lineage", "Production ML"), "expertVerified" to true, "coverTheme" to "Data", "followerCount" to 104L, "followingCount" to 61L, "publicShareCount" to 10L, "status" to "active")
        )
        val frameByUid = mapOf(
            "preview-alex" to "verified_signature",
            "preview-mira" to "verified_signature",
            "preview-elena" to "research_arc",
            "preview-david" to "signal_orbit",
            "preview-jonas" to "forecast_compass",
            "preview-maya" to "verified_signature",
        )
        val identityExtras = mapOf(
            ShiftInViewSession.PREVIEW_UID to mapOf<String, Any>(
                "currentFocus" to "Agentic AI + verification", "askMeAbout" to listOf("AI agents", "source quality", "research workflows"),
                "dailyThought" to "The interesting AI story today is less model size and more what can be verified after deployment.",
                "dailyThoughtTopic" to "AI systems", "dailyThoughtExpiresAt" to Timestamp(java.util.Date(now + 19 * 60 * 60_000L)),
            ),
            "preview-alex" to mapOf<String, Any>("currentFocus" to "On-device multimodal AI", "askMeAbout" to listOf("Edge AI", "inference", "AI infrastructure"), "dailyThought" to "Local inference is becoming a product constraint, not just a benchmark category.", "dailyThoughtTopic" to "Edge AI", "dailyThoughtExpiresAt" to Timestamp(java.util.Date(now + 11 * 60 * 60_000L))),
            "preview-elena" to mapOf<String, Any>("currentFocus" to "Humanoid manipulation", "askMeAbout" to listOf("Robotics", "manipulation", "autonomy"), "dailyThought" to "Show me failed grasps and recovery traces — successful demos are the easy part.", "dailyThoughtTopic" to "Robotics", "dailyThoughtExpiresAt" to Timestamp(java.util.Date(now + 16 * 60 * 60_000L))),
            "preview-priya" to mapOf<String, Any>("currentFocus" to "Protein design benchmarks", "askMeAbout" to listOf("Biotech", "protein design", "scientific benchmarks")),
            "preview-hana" to mapOf<String, Any>("currentFocus" to "Autonomy safety datasets", "askMeAbout" to listOf("Mobility", "safety cases", "dataset quality")),
        )
        profiles.forEach { profile ->
            val uid = profile["uid"].toString()
            val enriched = profile + (identityExtras[uid] ?: emptyMap()) + mapOf("selectedFrameId" to frameByUid[uid].orEmpty())
            db.document("publicProfiles/$uid").set(enriched)
            db.document("profileHandles/${profile["handle"]}").set(mapOf("uid" to uid, "handle" to profile["handle"]))
        }
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/preferences/social").set(mapOf("mentionPrivacy" to "everyone", "updatedAt" to Timestamp.now()))
        db.document("users/preview-alex/preferences/social").set(mapOf("mentionPrivacy" to "connections", "updatedAt" to Timestamp.now()))
        db.document("users/preview-mira/preferences/social").set(mapOf("mentionPrivacy" to "off", "updatedAt" to Timestamp.now()))
        profiles.map { it["uid"].toString() }.filter { it !in setOf(ShiftInViewSession.PREVIEW_UID, "preview-alex", "preview-mira") }.forEach { uid ->
            db.document("users/$uid/preferences/social").set(mapOf("mentionPrivacy" to "everyone", "updatedAt" to Timestamp.now()))
        }
        val shareTime = Timestamp(java.util.Date(now - 20 * 60_000L))
        db.document("publicShares/preview-share-1").set(mapOf(
            "uid" to "preview-alex", "clusterId" to "nebula-edge", "title" to developments[0].title,
            "note" to "On-device multimodality is becoming a product-design question, not only a model-size question.",
            "authorName" to "Alex Morgan", "authorHandle" to "alexsystems", "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_alex", "authorFrameId" to (frameByUid["preview-alex"] ?: ""), "createdAt" to shareTime, "updatedAt" to shareTime,
            "format" to "question", "hashtags" to listOf("edgeai", "multimodal"), "coAuthorUids" to listOf("preview-mira"),
            "coAuthorHandles" to listOf("mirasec"), "pendingCoAuthorUids" to emptyList<String>(), "pendingCoAuthorHandles" to emptyList<String>(),
            "updateNote" to "Added the verification angle.", "editCount" to 1L, "aiAssisted" to false,
            "mediaUrl" to previewImageUrl(developments[0].topic),
            "mentionUids" to emptyList<String>(), "mentionHandles" to emptyList<String>(),
            "socialStats" to mapOf("commentCount" to 4L, "reactionCount" to 21L, "reactionCounts" to mapOf("useful" to 21L, "insightful" to 9L, "curious" to 6L, "idea" to 5L, "needs_evidence" to 2L), "reactionTotal" to 43L, "ratingCount" to 13L, "ratingSum" to 61.1, "ratingAvg" to 4.7)
        ))
        db.document("publicShares/preview-share-2").set(mapOf(
            "uid" to "preview-mira", "clusterId" to "orbit-security", "title" to developments[4].title,
            "note" to "Passkey-first defaults matter most when recovery and device migration are equally usable.",
            "authorName" to "Mira Chen", "authorHandle" to "mirasec", "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_mira", "authorFrameId" to (frameByUid["preview-mira"] ?: ""), "createdAt" to Timestamp(java.util.Date(now - 55 * 60_000L)),
            "updatedAt" to Timestamp(java.util.Date(now - 50 * 60_000L)), "format" to "takeaway", "hashtags" to listOf("passkeys", "security"),
            "coAuthorUids" to emptyList<String>(), "coAuthorHandles" to emptyList<String>(), "pendingCoAuthorUids" to emptyList<String>(),
            "pendingCoAuthorHandles" to emptyList<String>(), "updateNote" to "", "editCount" to 0L, "aiAssisted" to true,
            "mediaUrl" to "",
            "mentionUids" to emptyList<String>(), "mentionHandles" to emptyList<String>(),
            "socialStats" to mapOf("commentCount" to 3L, "reactionCount" to 15L, "reactionCounts" to mapOf("useful" to 15L, "insightful" to 7L, "curious" to 4L, "idea" to 3L, "needs_evidence" to 1L), "reactionTotal" to 30L, "ratingCount" to 10L, "ratingSum" to 45.0, "ratingAvg" to 4.5)
        ))
        val livelyShares = listOf(
            listOf("preview-share-robotics", "preview-elena", "vector-robotics", "Elena Rossi", "elenarobotics", "shiftinview_avatar_elena", "The interesting part is not the demo speed — it is whether readable incident traces help operators trust mixed human/robot workflows. 🤖", "takeaway", listOf("robotics", "warehouse", "automation"), 4L, 13L, 4.7),
            listOf("preview-share-chips", "preview-david", "atlas-chips", "David Park", "siliconbrief", "shiftinview_avatar_david", "Lower power claims matter only if throughput and memory pressure hold under real inference batches. Watching the independent benchmarks. 👀", "discussion", listOf("chips", "accelerators", "aiinfra"), 5L, 18L, 4.8),
            listOf("preview-share-cloud", "preview-aylin", "northstar-cloud", "Aylin Demir", "grecompute", "shiftinview_avatar_aylin", "Carbon-aware scheduling is useful when users can see the delay trade-off instead of getting a green badge with no operational context. 💡", "takeaway", listOf("cloud", "sustainablecomputing"), 1L, 4L, 4.4),
            listOf("preview-share-quantum", "preview-jonas", "qubit-river", "Jonas Weber", "qubitnotes", "shiftinview_avatar_jonas", "The milestone is worth following, but reproducibility across hardware conditions is still the real gate. One result is not a trajectory. 🔬", "discussion", listOf("quantum", "research"), 6L, 16L, 4.9),
            listOf("preview-share-devices", "preview-sofia", "prism-display", "Sofia Alvarez", "productsignals", "shiftinview_avatar_sofia", "Efficiency gains become product signals only when brightness, heat and battery life improve together in shipping devices.", "question", listOf("devices", "displaytech"), 1L, 2L, 4.0),
            listOf("preview-share-space", "preview-noah", "aurelia-orbit", "Noah Williams", "orbitalnotes", "shiftinview_avatar_noah", "The rendezvous demo is useful because fault recovery is included. I want to see what happens when relative-navigation confidence drops mid-approach. 🛰️", "question", listOf("space", "autonomy", "orbit"), 4L, 14L, 4.7),
            listOf("preview-share-biotech", "preview-priya", "helix-bio", "Priya Nair", "biodesignlog", "shiftinview_avatar_priya", "A benchmark is only as good as the synthesis constraints it exposes. Nice to see wet-lab feasibility treated as a first-class metric. 🧬", "takeaway", listOf("biotech", "proteindesign", "benchmarks"), 5L, 20L, 4.9),
            listOf("preview-share-opensource", "preview-tomas", "forge-open", "Tomás Silva", "opencodewatch", "shiftinview_avatar_tomas", "Open governance can reduce platform risk, but only if compatibility decisions are transparent and boring. The roadmap matters more than the announcement. 🧩", "discussion", listOf("opensource", "developertools", "governance"), 4L, 17L, 4.6),
            listOf("preview-share-mobility", "preview-hana", "motion-autonomy", "Hana Lee", "mobilitytrace", "shiftinview_avatar_hana", "The intervention traces are the strongest part of this dataset. Edge cases without operator context can make safety benchmarks look cleaner than reality. 🚗", "takeaway", listOf("autonomy", "mobility", "safety"), 5L, 19L, 4.8),
            listOf("preview-share-climate", "preview-lucas", "solace-battery", "Lucas Meyer", "climatestack", "shiftinview_avatar_lucas", "Faster charging is interesting, but the published temperature window and cycle-retention curve are what make this worth following. 🔋", "discussion", listOf("batteries", "climatetech", "energy"), 3L, 12L, 4.5),
            listOf("preview-share-data", "preview-maya", "delta-data", "Maya Brooks", "datapathways", "shiftinview_avatar_maya", "Signed lineage checkpoints sound boring — which is exactly why they could matter in production. The question is whether teams can inspect them without a forensic project. 🔎", "question", listOf("data", "lineage", "mlops"), 4L, 15L, 4.7),
            listOf("preview-share-fieldbot", "preview-elena", "fieldbot-hands", "Elena Rossi", "elenarobotics", "shiftinview_avatar_elena", "Tactile sensing gets more interesting when the recovery behavior is visible. Show me the failed grasps, not just the successful montage. 🤖", "discussion", listOf("robotics", "manipulation", "tactile"), 6L, 23L, 4.9),
            listOf("preview-share-startup", "preview-sofia", "sable-startup", "Sofia Alvarez", "productsignals", "shiftinview_avatar_sofia", "A funding round is not a product signal by itself. I’m watching whether local-AI tooling becomes easier enough for ordinary app teams to adopt. 👀", "takeaway", listOf("startups", "localai", "developertools"), 0L, 1L, 3.8)
        )
        livelyShares.forEachIndexed { index, row ->
            val id = row[0] as String; val uid = row[1] as String; val clusterId = row[2] as String
            val item = developments.first { it.id == clusterId }
            val avatar = row[5] as String
            db.document("publicShares/$id").set(mapOf(
                "uid" to uid, "clusterId" to clusterId, "title" to item.title, "note" to row[6] as String,
                "authorName" to row[3] as String, "authorHandle" to row[4] as String, "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/$avatar", "authorFrameId" to (frameByUid[uid] ?: ""),
                "createdAt" to Timestamp(java.util.Date(now - (75 + index * 24) * 60_000L)), "updatedAt" to Timestamp(java.util.Date(now - (70 + index * 24) * 60_000L)),
                "format" to row[7] as String, "hashtags" to row[8] as List<String>, "coAuthorUids" to emptyList<String>(), "coAuthorHandles" to emptyList<String>(),
                "pendingCoAuthorUids" to emptyList<String>(), "pendingCoAuthorHandles" to emptyList<String>(), "updateNote" to "", "editCount" to 0L, "aiAssisted" to false,
                "mentionUids" to emptyList<String>(), "mentionHandles" to emptyList<String>(),
                "mediaUrl" to if (index % 3 == 1) "" else previewImageUrl(item.topic),
                "socialStats" to mapOf(
                    "commentCount" to row[9] as Long,
                    "reactionCount" to row[10] as Long,
                    "reactionCounts" to mapOf(
                        "useful" to row[10] as Long,
                        "insightful" to (4L + index % 6),
                        "curious" to (2L + index % 5),
                        "idea" to (1L + index % 4),
                        "needs_evidence" to (index % 3).toLong()
                    ),
                    "reactionTotal" to ((row[10] as Long) + (4L + index % 6) + (2L + index % 5) + (1L + index % 4) + (index % 3)),
                    "ratingCount" to ((row[10] as Long) / 3L).coerceIn(1L, 8L),
                    "ratingSum" to (((row[10] as Long) / 3L).coerceIn(1L, 8L) * (row[11] as Double)),
                    "ratingAvg" to row[11] as Double
                )
            ))
        }

        val leadPostComments = mapOf(
            "preview-share-1" to "The local-model angle is useful, but I would still compare recovery behavior before calling it a product shift. 👀",
            "preview-share-2" to "Migration is the real test. Passwordless defaults are only as good as the recovery path.",
            "preview-share-robotics" to "Readable incident traces are underrated. I would also want failure-mode clips, not only aggregate success rates. 👀",
            "preview-share-chips" to "Power per task matters more to me than headline TDP when the batch shape changes.",
            "preview-share-cloud" to "The product question is whether teams can opt out when latency matters more than carbon timing.",
            "preview-share-quantum" to "Agreed — one reproducible external result would change the confidence level more than another announcement.",
            "preview-share-devices" to "Thermals are the part I would watch; efficiency claims can disappear in sustained use.",
            "preview-share-space" to "Fault recovery makes this more interesting than a clean-path rendezvous demo. I’d like to see degraded-sensor cases too. 🛰️",
            "preview-share-biotech" to "The benchmark design is refreshingly explicit about what it cannot measure. That makes follow-up studies easier to interpret.",
            "preview-share-opensource" to "Governance only becomes real when users can predict what happens to compatibility under pressure.",
            "preview-share-mobility" to "Intervention traces are the closest thing here to an operational narrative. Good inclusion.",
            "preview-share-climate" to "Cycle retention under the faster charge profile is the number I’m saving, not the headline charge time. 🔋",
            "preview-share-data" to "If the lineage object is portable across tools, this could matter beyond one vendor’s stack.",
            "preview-share-fieldbot" to "Failed grasps are exactly the data I’d want to inspect before believing the recovery-policy claim.",
            "preview-share-startup" to "The adoption test is whether a small team can ship local inference without becoming a model-ops team.",
            "${ShiftInViewSession.PREVIEW_UID}_qubit-river" to "I read this more as a research milestone for now. The engineering label needs another independent hardware result."
        )
        val commentAuthors = listOf(
            listOf("preview-david", "David Park", "siliconbrief", "david"),
            listOf("preview-elena", "Elena Rossi", "elenarobotics", "elena"),
            listOf("preview-sofia", "Sofia Alvarez", "productsignals", "sofia"),
            listOf("preview-alex", "Alex Morgan", "alexsystems", "alex"),
            listOf("preview-aylin", "Aylin Demir", "grecompute", "aylin"),
            listOf("preview-hana", "Hana Lee", "mobilitytrace", "hana"),
            listOf("preview-jonas", "Jonas Weber", "qubitnotes", "jonas"),
            listOf("preview-maya", "Maya Brooks", "datapathways", "maya"),
            listOf("preview-noah", "Noah Williams", "orbitalnotes", "noah"),
            listOf("preview-tomas", "Tomás Silva", "opencodewatch", "tomas"),
            listOf("preview-priya", "Priya Nair", "biodesignlog", "priya"),
            listOf("preview-lucas", "Lucas Meyer", "climatestack", "lucas")
        )
        val followUpComments = listOf(
            "Useful angle. I’m saving this to compare with the next update. 💡",
            "This is exactly where the follow-up evidence will matter. 🔎",
            "The headline is interesting; the operational constraint is what I’d keep watching.",
            "I’d like one more independent source before treating this as durable.",
            "Good distinction between a demo result and something teams can actually use. 👀",
            "The source trail is stronger than I expected here — still worth revisiting after the next release."
        )
        val postCommentTargets = mutableListOf<Pair<String, Int>>()
        postCommentTargets += "preview-share-1" to 4
        postCommentTargets += "preview-share-2" to 3
        livelyShares.forEach { row -> postCommentTargets += (row[0] as String) to (row[9] as Long).toInt() }
        postCommentTargets += "${ShiftInViewSession.PREVIEW_UID}_qubit-river" to 2
        postCommentTargets.forEachIndexed { targetIndex, (shareId, total) ->
            repeat(total.coerceAtLeast(0)) { commentIndex ->
                val author = commentAuthors[(targetIndex + commentIndex) % commentAuthors.size]
                val id = "seed_${targetIndex}_$commentIndex"
                val isReply = commentIndex == 1 && total > 1
                val text = if (commentIndex == 0) {
                    leadPostComments[shareId] ?: followUpComments[targetIndex % followUpComments.size]
                } else followUpComments[(targetIndex + commentIndex) % followUpComments.size]
                db.document("publicShares/$shareId/comments/$id").set(mapOf(
                    "authorUid" to author[0], "authorName" to author[1], "authorHandle" to author[2],
                    "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_${author[3]}", "authorFrameId" to (frameByUid[author[0]] ?: ""),
                    "text" to text,
                    "parentCommentId" to if (isReply) "seed_${targetIndex}_0" else "",
                    "replyToHandle" to if (isReply) commentAuthors[targetIndex % commentAuthors.size][2] else "",
                    "mentionUids" to emptyList<String>(), "mentionHandles" to emptyList<String>(),
                    "likeCount" to (1L + ((targetIndex + commentIndex) % 5)),
                    "reactionCounts" to mapOf(
                        "useful" to (1L + ((targetIndex + commentIndex) % 5)),
                        "insightful" to ((targetIndex + commentIndex) % 4).toLong(),
                        "curious" to ((targetIndex + commentIndex + 1) % 3).toLong(),
                        "idea" to ((commentIndex + 1) % 3).toLong(),
                        "not_useful" to ((targetIndex + commentIndex) % 3).toLong(),
                        "needs_evidence" to if ((targetIndex + commentIndex + 1) % 4 == 0) 1L else 0L
                    ),
                    "replyCount" to if (commentIndex == 0 && total > 1) 1L else 0L,
                    "status" to "active",
                    "createdAt" to Timestamp(java.util.Date(now - (48 + targetIndex * 17 + commentIndex * 5) * 60_000L)),
                    "updatedAt" to Timestamp(java.util.Date(now - (48 + targetIndex * 17 + commentIndex * 5) * 60_000L))
                ))
            }
        }

        db.document("storyClusters/nebula-edge/comments/preview-comment-1").set(mapOf(
            "authorUid" to "preview-alex", "authorName" to "Alex Morgan", "authorHandle" to "alexsystems",
            "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_alex", "authorFrameId" to (frameByUid["preview-alex"] ?: ""), "text" to "The useful question is which tasks can stay local without degrading verification. #EdgeAI",
            "status" to "active", "createdAt" to shareTime, "updatedAt" to shareTime, "parentCommentId" to "", "replyToHandle" to "",
            "likeCount" to 3L, "reactionCounts" to mapOf("useful" to 3L, "not_useful" to 1L, "insightful" to 2L, "curious" to 1L, "idea" to 1L, "needs_evidence" to 1L), "replyCount" to 1L, "edited" to false, "mentionUids" to emptyList<String>(), "mentionHandles" to emptyList<String>()
        ))
        db.document("developmentReactions/${ShiftInViewSession.PREVIEW_UID}_nebula-edge").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "clusterId" to "nebula-edge", "reaction" to "useful", "createdAt" to shareTime
        ))
        db.document("communityAssessments/${ShiftInViewSession.PREVIEW_UID}_nebula-edge").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "clusterId" to "nebula-edge", "importance" to 5.0, "credibility" to 4.0, "updatedAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/collections/preview-ai").set(mapOf(
            "name" to "AI systems to watch", "ownerUid" to ShiftInViewSession.PREVIEW_UID, "visibility" to "private",
            "description" to "Fictional preview collection.", "collaboratorUids" to emptyList<String>(), "itemCount" to 2L,
            "createdAt" to shareTime, "updatedAt" to shareTime
        ))
        listOf("nebula-edge", "lumen-agent").forEachIndexed { index, clusterId ->
            val item = if (index == 0) developments[0] else developments[3]
            db.document("users/${ShiftInViewSession.PREVIEW_UID}/collections/preview-ai/items/$clusterId").set(mapOf(
                "clusterId" to clusterId, "title" to item.title, "eventType" to item.eventType, "signalScore" to item.signal,
                "topics" to listOf(item.topic), "entities" to item.entities, "addedAt" to shareTime
            ))
        }

        // Make the closed preview exercise the real product surface instead of looking empty.
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/collections/preview-public-security").set(mapOf(
            "name" to "Security patterns worth keeping", "ownerUid" to ShiftInViewSession.PREVIEW_UID, "visibility" to "public",
            "description" to "A fictional public collection that demonstrates profile sharing.", "collaboratorUids" to emptyList<String>(),
            "itemCount" to 1L, "createdAt" to shareTime, "updatedAt" to shareTime
        ))
        val security = developments[4]
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/collections/preview-public-security/items/${security.id}").set(mapOf(
            "clusterId" to security.id, "title" to security.title, "eventType" to security.eventType, "signalScore" to security.signal,
            "topics" to listOf(security.topic), "entities" to security.entities, "addedAt" to shareTime
        ))
        db.document("publicProfiles/${ShiftInViewSession.PREVIEW_UID}").set(mapOf(
            "showcaseItems" to listOf(
                mapOf("type" to "collection", "id" to "preview-public-security", "title" to "Security patterns worth keeping", "targetId" to "preview-public-security")
            )
        ), com.google.firebase.firestore.SetOptions.merge())
        db.document("users/preview-alex/collections/preview-shared-frontier").set(mapOf(
            "name" to "Frontier systems — shared", "ownerUid" to "preview-alex", "visibility" to "shared",
            "description" to "A fictional shared collection with Preview Reader as collaborator.",
            "collaboratorUids" to listOf(ShiftInViewSession.PREVIEW_UID), "itemCount" to 2L,
            "createdAt" to shareTime, "updatedAt" to shareTime
        ))
        listOf(developments[1], developments[2]).forEach { item ->
            db.document("users/preview-alex/collections/preview-shared-frontier/items/${item.id}").set(mapOf(
                "clusterId" to item.id, "title" to item.title, "eventType" to item.eventType, "signalScore" to item.signal,
                "topics" to listOf(item.topic), "entities" to item.entities, "addedAt" to shareTime, "addedByUid" to "preview-alex"
            ))
        }

        db.document("publicShares/${ShiftInViewSession.PREVIEW_UID}_qubit-river").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "clusterId" to "qubit-river", "title" to developments[2].title,
            "note" to "I’m watching whether @alexsystems sees this as a research milestone or an engineering milestone.",
            "authorName" to "Preview Reader", "authorHandle" to "previewreader", "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_preview", "createdAt" to Timestamp(java.util.Date(now - 8 * 60_000L)),
            "updatedAt" to Timestamp(java.util.Date(now - 4 * 60_000L)), "format" to "discussion", "hashtags" to listOf("quantum", "research"),
            "coAuthorUids" to emptyList<String>(), "coAuthorHandles" to emptyList<String>(), "pendingCoAuthorUids" to listOf("preview-alex"),
            "pendingCoAuthorHandles" to listOf("alexsystems"), "updateNote" to "Clarified what I am watching next.", "editCount" to 1L, "aiAssisted" to false,
            "mentionUids" to listOf("preview-alex"), "mentionHandles" to listOf("alexsystems"),
            "socialStats" to mapOf("commentCount" to 2L, "reactionCount" to 8L, "reactionCounts" to mapOf("useful" to 8L, "insightful" to 4L, "curious" to 3L, "idea" to 2L, "needs_evidence" to 1L), "reactionTotal" to 18L, "ratingCount" to 5L, "ratingSum" to 22.5, "ratingAvg" to 4.5)
        ))
        db.document("storyClusters/nebula-edge/comments/preview-comment-mention").set(mapOf(
            "authorUid" to "preview-mira", "authorName" to "Mira Chen", "authorHandle" to "mirasec",
            "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_mira", "text" to "@previewreader the recovery path is the detail I’d compare across vendors.", "status" to "active",
            "createdAt" to Timestamp(java.util.Date(now - 6 * 60_000L)), "updatedAt" to Timestamp(java.util.Date(now - 6 * 60_000L)),
            "parentCommentId" to "preview-comment-1", "replyToHandle" to "alexsystems", "likeCount" to 2L, "reactionCounts" to mapOf("useful" to 2L, "not_useful" to 1L, "insightful" to 1L, "curious" to 2L, "idea" to 0L, "needs_evidence" to 0L), "replyCount" to 0L, "edited" to false,
            "mentionUids" to listOf(ShiftInViewSession.PREVIEW_UID), "mentionHandles" to listOf("previewreader")
        ))

        db.document("userFollows/${ShiftInViewSession.PREVIEW_UID}_preview-alex").set(mapOf(
            "followerUid" to ShiftInViewSession.PREVIEW_UID, "targetUid" to "preview-alex", "createdAt" to shareTime
        ))
        db.document("userFollows/preview-alex_${ShiftInViewSession.PREVIEW_UID}").set(mapOf(
            "followerUid" to "preview-alex", "targetUid" to ShiftInViewSession.PREVIEW_UID, "createdAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/following/topic_ai").set(mapOf("type" to "topic", "label" to "AI", "normalizedLabel" to "ai", "createdAt" to shareTime))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/following/entity_nebulacore").set(mapOf("type" to "entity", "label" to "NebulaCore", "normalizedLabel" to "nebulacore", "createdAt" to shareTime))

        db.document("digestSubscribers/${ShiftInViewSession.PREVIEW_UID}").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "dailyEnabled" to true, "weeklyEnabled" to true,
            "localHour" to 8L, "timeZone" to java.util.TimeZone.getDefault().id, "updatedAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/digests/preview-daily").set(mapOf(
            "kind" to "daily", "title" to "Daily Shift · Preview", "clusterIds" to listOf("nebula-edge", "qubit-river", "orbit-security"),
            "articleIds" to listOf("preview-article-1", "preview-article-3", "preview-article-5"), "createdAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/digests/preview-weekly").set(mapOf(
            "kind" to "weekly", "title" to "Weekly Shift · Preview", "clusterIds" to developments.take(6).map { it.id },
            "articleIds" to (1..6).map { "preview-article-$it" }, "createdAt" to Timestamp(java.util.Date(now - 18 * 60 * 60_000L))
        ))

        db.document("users/${ShiftInViewSession.PREVIEW_UID}/watchlists/preview-watch-ai").set(mapOf(
            "name" to "AI systems", "topics" to listOf("AI"), "entities" to listOf("NebulaCore", "LumenStack"), "createdAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/alerts/preview-alert-passkeys").set(mapOf(
            "type" to "topic", "label" to "Security", "normalizedLabel" to "security", "eventType" to "Security",
            "highSignalOnly" to false, "enabled" to true, "createdAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/watchQuestions/preview-question-local-ai").set(mapOf(
            "type" to "topic", "label" to "AI", "question" to "Which useful multimodal tasks can move on-device without weakening verification?",
            "status" to "open", "createdAt" to shareTime, "updatedAt" to shareTime
        ))

        // Rich product-parity preview fixtures for search, source transparency, coverage roles and edit history.
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/preferences/feedControls").set(mapOf(
            "scope" to "global", "localRegions" to listOf("Türkiye", "Germany"), "muteWords" to listOf("giveaway"),
            "boostWords" to listOf("multimodal", "robotics"), "preferPrimaryResearchOfficial" to true, "updatedAt" to shareTime
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/savedSearches/preview-edge-search").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "query" to "edge AI", "topic" to "AI", "entity" to "", "source" to "",
            "eventType" to "", "highSignalOnly" to true, "primarySourceOnly" to false, "sort" to "relevance",
            "alertEnabled" to true, "createdAt" to shareTime, "updatedAt" to shareTime
        ))
        db.document("publicShares/preview-share-1/revisions/preview-revision-1").set(mapOf(
            "note" to "Earlier fictional version of the same question.", "format" to "question", "hashtags" to listOf("edgeai"),
            "coAuthorHandles" to emptyList<String>(), "updateNote" to "", "aiAssisted" to false,
            "capturedAt" to Timestamp(java.util.Date(now - 80 * 60_000L))
        ))
        db.document("publicShares/${ShiftInViewSession.PREVIEW_UID}_qubit-river/revisions/preview-revision-1").set(mapOf(
            "note" to "Earlier fictional draft of this public discussion.", "format" to "discussion", "hashtags" to listOf("quantum"),
            "coAuthorHandles" to emptyList<String>(), "updateNote" to "", "aiAssisted" to false,
            "capturedAt" to Timestamp(java.util.Date(now - 25 * 60_000L))
        ))
        db.document("commentLikes/${ShiftInViewSession.PREVIEW_UID}_nebula-edge_preview-comment-1").set(mapOf(
            "uid" to ShiftInViewSession.PREVIEW_UID, "clusterId" to "nebula-edge", "commentId" to "preview-comment-1", "createdAt" to shareTime
        ))

        val extraCoverageArticles = listOf(
            Triple("preview-nebula-support", "Independent lab reproduces part of NebulaCore's fictional latency claim", "supporting"),
            Triple("preview-nebula-challenge", "Fictional benchmark finds limits in longer multimodal tasks", "challenging"),
            Triple("preview-nebula-context", "Edge-AI deployment constraints remain device-specific", "context")
        )
        extraCoverageArticles.forEachIndexed { index, row ->
            db.document("articles/${row.first}").set(mapOf(
                "title" to row.second, "summary" to "Fictional coverage created only to exercise ShiftInView's structured coverage comparison.",
                "sourceName" to listOf("Northwind Research", "VectorBench Lab", "Systems Context")[index],
                "sourceType" to if (index < 2) "research" else "secondary",
                "sourceCountry" to listOf("Germany", "United Kingdom", "Türkiye")[index],
                "sourceUrl" to "https://example.invalid/coverage/${row.first}", "canonicalUrl" to "https://example.invalid/coverage/${row.first}",
                "topics" to listOf("AI", "Edge AI"), "entities" to listOf("NebulaCore"),
                "publishedAt" to Timestamp(java.util.Date(now - (index + 2) * 45 * 60_000L)), "clusterId" to "nebula-edge",
                "authorUid" to "", "importanceScore" to 78.0 - index, "eventType" to "Research", "coverageRole" to row.third,
                "aiGeneratedSummary" to (index == 2)
            ))
        }
        db.document("storyClusters/nebula-edge").set(mapOf(
            "articleIds" to listOf("preview-article-1", "preview-nebula-support", "preview-nebula-challenge", "preview-nebula-context"),
            "sourceNames" to listOf("NebulaCore Research", "Northwind Research", "VectorBench Lab", "Systems Context"), "sourceCount" to 4L
        ), com.google.firebase.firestore.SetOptions.merge())
        db.document("sourceProfiles/example-invalid").set(mapOf(
            "displayName" to "Preview source profile", "domain" to "example.invalid", "sourceType" to "primary", "articleCount" to 42L,
            "primaryCount" to 12L, "transparencyScore" to 84.0, "primaryRatio" to 0.29, "metadataCompleteness" to 0.94,
            "structuredClaimCoverage" to 0.81, "updatedAt" to shareTime
        ))
        db.document("articles/preview-article-1/versions/preview-version-1").set(mapOf(
            "title" to developments[0].title, "summary" to "Earlier fictional summary before a clarification was added.",
            "sourceUrl" to "https://example.invalid/shiftinview/nebula-edge", "topics" to listOf("AI"), "entities" to listOf("NebulaCore"),
            "eventType" to "New model", "changedFields" to listOf("summary", "entities"),
            "capturedAt" to Timestamp(java.util.Date(now - 2 * 60 * 60_000L))
        ))

        db.document("users/${ShiftInViewSession.PREVIEW_UID}/notifications/preview-mention-comment").set(mapOf(
            "title" to "You were mentioned", "body" to "Mira mentioned you in a comment.", "systemKind" to "mention",
            "mentionContext" to "comment", "clusterId" to "nebula-edge", "commentId" to "preview-comment-mention",
            "profileUid" to "preview-mira", "mentionAuthorName" to "Mira Chen", "mentionAuthorHandle" to "mirasec",
            "read" to false, "createdAt" to Timestamp(java.util.Date(now - 5 * 60_000L))
        ))
        db.document("users/${ShiftInViewSession.PREVIEW_UID}/notifications/preview-follower").set(mapOf(
            "title" to "New follower", "body" to "Alex Morgan followed you.", "systemKind" to "new_follower",
            "profileUid" to "preview-alex", "followerName" to "Alex Morgan", "followerHandle" to "alexsystems",
            "read" to false, "createdAt" to Timestamp(java.util.Date(now - 18 * 60_000L))
        ))
    }


    private fun previewImageUrl(topic: String): String = when (topic.lowercase()) {
        "security" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_security"
        "robotics" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_robotics"
        "quantum" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_quantum"
        "chips" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_chips"
        "cloud" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_cloud"
        "devices" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_devices"
        "space" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_space"
        "biotech" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_biotech"
        "climate tech" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_climate"
        "open source" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_open_source"
        "mobility" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_mobility"
        "data" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_data"
        "xr" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_xr"
        "startups" -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_open_source"
        else -> "android.resource://com.shiftinview.app/drawable/shiftinview_visual_ai"
    }

    private data class PreviewDevelopment(
        val id: String, val title: String, val summary: String, val source: String,
        val topic: String, val entities: List<String>, val signal: Double,
        val sourceCount: Int, val eventType: String
    )
}
