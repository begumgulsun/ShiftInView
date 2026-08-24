package com.shiftinview.app

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate

/**
 * System UI localization only. Source article text is never silently rewritten here.
 * English is the canonical product copy; Turkish translations cover the product shell,
 * labels and methodology terms. Source content can be translated separately when a
 * translation module exists.
 */
object ShiftInViewI18n {
    private val ids: Map<String, Int> = mapOf(
        "Choose English or Turkish for the ShiftInView interface. Source-language articles stay separate from the interface language." to R.string.shiftinview_language_first_subtitle,
        "Comment" to R.string.shiftinview_comment_action,
        "Rate" to R.string.shiftinview_rate_action,
        "Useful" to R.string.shiftinview_useful_action,
        "Useful ✓" to R.string.shiftinview_useful_checked,
        "Based only on recent public sharing behavior; followers and likes do not affect these insights." to R.string.shiftinview_reader_insights_basis,
        "Often shares a public development close to its first meaningful ShiftInView update." to R.string.shiftinview_insight_early_detail,
        "A large share of recent public posts point to developments with a primary source available." to R.string.shiftinview_insight_primary_detail,
        "Recent public shares frequently involve developments supported by three or more sources." to R.string.shiftinview_insight_diverse_detail,
        "Recent public shares tend to concentrate on higher-signal developments rather than raw volume." to R.string.shiftinview_insight_signal_detail,
        "Choose your language" to R.string.shiftinview_choose_your_language,
        "Choose the language you want to use in menus, labels, buttons and explanations. You can change it later from Profile." to R.string.shiftinview_choose_language_explainer,
        "Source articles are not silently rewritten. Translation remains an explicit reading action." to R.string.shiftinview_source_language_explainer,
        "What should ShiftInView watch?" to R.string.shiftinview_what_should_watch,
        "Choose 3–5 areas for your starting intelligence feed. You can refine them later." to R.string.shiftinview_starting_feed_explainer,
        "Choose 3–5 interests" to R.string.shiftinview_choose_interests,
        "Join the discussion" to R.string.shiftinview_join_discussion,
        "Write a comment… Type @ to mention someone" to R.string.shiftinview_write_comment_mention,
        "Write a comment first." to R.string.shiftinview_write_comment_first,
        "Comment posted" to R.string.shiftinview_comment_posted,
        "Reader insights" to R.string.shiftinview_reader_insights,
        "Not enough public activity yet." to R.string.shiftinview_not_enough_public_activity,
        "Change profile photo" to R.string.shiftinview_change_profile_photo,
        "Profile photo updated" to R.string.shiftinview_profile_photo_updated,
        "Could not update profile photo" to R.string.shiftinview_profile_photo_update_failed,
        "Your public reader profile" to R.string.shiftinview_your_public_reader_profile,
        "Early spotter" to R.string.shiftinview_early_spotter,
        "Primary-source leaning" to R.string.shiftinview_primary_source_leaning,
        "Source-diverse" to R.string.shiftinview_source_diverse,
        "High-signal focus" to R.string.shiftinview_high_signal_focus,
        "Strongest public focus" to R.string.shiftinview_strongest_public_focus,
        "Verified expertise" to R.string.shiftinview_verified_expertise,
        "Needs review" to R.string.shiftinview_needs_review,
        "Grouping confidence" to R.string.shiftinview_grouping_confidence,
        "AI-assisted" to R.string.shiftinview_restore_ai_assisted_d570c803,
        "AI-assisted summary" to R.string.shiftinview_restore_ai_assisted_summary_59e06cdc,
        "AI-assisted writing or editing" to R.string.shiftinview_restore_ai_assisted_writing_or_editing_7b75641b,
        "Accepting adds your profile to this public development post. Evidence quality remains unchanged." to R.string.shiftinview_restore_accepting_adds_your_profile_to_this_public_development_post_evid_221755ae,
        "Advanced search" to R.string.shiftinview_restore_advanced_search_6db75ea6,
        "Alert me when this search has a new matching development" to R.string.shiftinview_restore_alert_me_when_this_search_has_a_new_matching_development_02411e97,
        "Alerts off" to R.string.shiftinview_restore_alerts_off_a8c6a421,
        "Alerts on" to R.string.shiftinview_restore_alerts_on_01f7dc7e,
        "All comments" to R.string.shiftinview_restore_all_comments_1225c9b4,
        "All comments loaded." to R.string.shiftinview_restore_all_comments_loaded_ec1c8fbf,
        "Boosted words, comma separated" to R.string.shiftinview_restore_boosted_words_comma_separated_5d7ae6a4,
        "Choose your interface language and the areas you want ShiftInView to watch first. Both can be changed later." to R.string.shiftinview_restore_choose_your_interface_language_and_the_areas_you_want_shiftinvie_80e0848c,
        "Close" to R.string.shiftinview_restore_close_bbfa773e,
        "Co-author invitation" to R.string.shiftinview_restore_co_author_invitation_0fb8ff7b,
        "Co-author invites pending" to R.string.shiftinview_restore_co_author_invites_pending_a1d2f8c6,
        "Co-authors" to R.string.shiftinview_restore_co_authors_c836e128,
        "Co-authors, e.g. @reader1, @reader2" to R.string.shiftinview_restore_co_authors_e_g_reader1_reader2_fb9ad14b,
        "Community assessment" to R.string.shiftinview_restore_community_assessment_f2322382,
        "Community posts" to R.string.shiftinview_restore_community_posts_316c59f7,
        "Company announcement" to R.string.shiftinview_restore_company_announcement_ccfbfca1,
        "Compare coverage" to R.string.shiftinview_restore_compare_coverage_6927e6c1,
        "Compare reporting roles and source independence. ShiftInView does not infer political bias from wording." to R.string.shiftinview_restore_compare_reporting_roles_and_source_independence_shiftinview_does_796788f2,
        "Complete setup to open your feed." to R.string.shiftinview_restore_complete_setup_to_open_your_feed_90e78416,
        "Could not remove share" to R.string.shiftinview_restore_could_not_remove_share_071bcbf8,
        "Could not save PDF" to R.string.shiftinview_restore_could_not_save_pdf_c97de4b3,
        "Could not save draft" to R.string.shiftinview_restore_could_not_save_draft_85fa2c9e,
        "Could not save feed controls" to R.string.shiftinview_restore_could_not_save_feed_controls_fc6993f0,
        "Could not update reaction" to R.string.shiftinview_restore_could_not_update_reaction_961b86d8,
        "Countries/regions, comma separated" to R.string.shiftinview_restore_countries_regions_comma_separated_706fed3a,
        "Coverage comparison" to R.string.shiftinview_restore_coverage_comparison_de819e83,
        "Coverage scope" to R.string.shiftinview_restore_coverage_scope_fba57a5a,
        "Development intelligence brief" to R.string.shiftinview_restore_development_intelligence_brief_b8811d41,
        "Developments connected to the topics, entities and readers you follow." to R.string.shiftinview_restore_developments_connected_to_the_topics_entities_and_readers_you_fo_f8d4704f,
        "Developments, topics, entities and reader discussion connected to this tag." to R.string.shiftinview_restore_developments_topics_entities_and_reader_discussion_connected_to__ebb9beba,
        "Discuss" to R.string.shiftinview_restore_discuss_85016ac7,
        "Draft saved" to R.string.shiftinview_restore_draft_saved_a706abd0,
        "Edit" to R.string.shiftinview_restore_edit_5301648d,
        "Edit comment" to R.string.shiftinview_restore_edit_comment_3b168257,
        "Edit history" to R.string.shiftinview_restore_edit_history_528df636,
        "Edited" to R.string.shiftinview_restore_edited_978e8c33,
        "Editorial visual for this development" to R.string.shiftinview_restore_editorial_visual_for_this_development_f5d89366,
        "Enter at least two characters." to R.string.shiftinview_restore_enter_at_least_two_characters_3c87d2e6,
        "Entity (optional)" to R.string.shiftinview_restore_entity_optional_a4a261c8,
        "Event type (optional)" to R.string.shiftinview_restore_event_type_optional_0e9aa754,
        "Expert profiles" to R.string.shiftinview_restore_expert_profiles_ea4ede00,
        "Expertise" to R.string.shiftinview_restore_expertise_ecb6b2f2,
        "Expertise areas (up to 8, comma separated)" to R.string.shiftinview_restore_expertise_areas_up_to_8_comma_separated_356de6ae,
        "Explore by signal space" to R.string.shiftinview_restore_explore_by_signal_space_70eca4e7,
        "Export development PDF" to R.string.shiftinview_restore_export_development_pdf_aeb62baa,
        "Feed controls" to R.string.shiftinview_restore_feed_controls_c6b313c1,
        "Feed controls saved" to R.string.shiftinview_restore_feed_controls_saved_7190fc6b,
        "Filter ShiftInView by topic, entity, source, event type and signal quality." to R.string.shiftinview_restore_filter_shiftinview_by_topic_entity_source_event_type_and_signal__edb7ddd7,
        "Foresight" to R.string.shiftinview_restore_foresight_b307e9b3,
        "Global" to R.string.shiftinview_restore_global_5f1184f7,
        "Global keeps worldwide coverage. Local focus keeps global coverage available but boosts sources whose country/region metadata matches your focus." to R.string.shiftinview_restore_global_keeps_worldwide_coverage_local_focus_keeps_global_coverag_18021438,
        "Hashtag" to R.string.shiftinview_restore_hashtag_2e3ebf74,
        "Hashtags" to R.string.shiftinview_restore_hashtags_338da6e1,
        "Hashtags, e.g. #AI #Robotics" to R.string.shiftinview_restore_hashtags_e_g_ai_robotics_6b6ee2b3,
        "High Signal only" to R.string.shiftinview_restore_high_signal_only_b6e34ab5,
        "Keyword controls" to R.string.shiftinview_restore_keyword_controls_fe8e97db,
        "Last 7 days" to R.string.shiftinview_restore_last_7_days_df833fe8,
        "Like" to R.string.shiftinview_restore_like_c7e02c95,
        "Loading reader activity…" to R.string.shiftinview_restore_loading_reader_activity_ee35949e,
        "Local focus" to R.string.shiftinview_restore_local_focus_8f8d32b9,
        "Metadata completeness" to R.string.shiftinview_restore_metadata_completeness_16ee35b3,
        "Momentum, persistence and the sequence of developments behind the current signal stage." to R.string.shiftinview_restore_momentum_persistence_and_the_sequence_of_developments_behind_the_b5576186,
        "Muted words hide matching developments from your personal feed. Boosted words raise matching developments only for you." to R.string.shiftinview_restore_muted_words_hide_matching_developments_from_your_personal_feed_b_2370e763,
        "Muted words, comma separated" to R.string.shiftinview_restore_muted_words_comma_separated_c39a6c33,
        "New saved-search match" to R.string.shiftinview_restore_new_saved_search_match_da7bae50,
        "Newest" to R.string.shiftinview_restore_newest_d0442824,
        "No context-only sources recorded." to R.string.shiftinview_restore_no_context_only_sources_recorded_12449f70,
        "No earlier versions recorded." to R.string.shiftinview_restore_no_earlier_versions_recorded_fd3c7088,
        "No public posts use this hashtag yet." to R.string.shiftinview_restore_no_public_posts_use_this_hashtag_yet_869e9965,
        "No saved searches yet." to R.string.shiftinview_restore_no_saved_searches_yet_c3af4307,
        "No structured evidence is available for this role yet." to R.string.shiftinview_restore_no_structured_evidence_is_available_for_this_role_yet_d6441bc2,
        "No timeline events yet." to R.string.shiftinview_restore_no_timeline_events_yet_257fe95d,
        "No verified expert profiles are available in this preview." to R.string.shiftinview_restore_no_verified_expert_profiles_are_available_in_this_preview_b4238e4c,
        "Official source" to R.string.shiftinview_restore_official_source_71277d13,
        "Open entity intelligence" to R.string.shiftinview_restore_open_entity_intelligence_49bb61b2,
        "Open topic intelligence" to R.string.shiftinview_restore_open_topic_intelligence_e491cf75,
        "PDF saved" to R.string.shiftinview_restore_pdf_saved_429bbaef,
        "PREVIEW" to R.string.shiftinview_restore_preview_eb22640f,
        "Post format" to R.string.shiftinview_restore_post_format_202777b6,
        "Post preview" to R.string.shiftinview_restore_post_preview_ecdf6303,
        "Prefer primary, research and official sources" to R.string.shiftinview_restore_prefer_primary_research_and_official_sources_e83094d0,
        "Preview" to R.string.shiftinview_restore_preview_f1fbb2b4,
        "Previous 7 days" to R.string.shiftinview_restore_previous_7_days_ba41ad87,
        "Previous public versions are preserved for transparency." to R.string.shiftinview_restore_previous_public_versions_are_preserved_for_transparency_38eaf091,
        "Previous version" to R.string.shiftinview_restore_previous_version_989537a3,
        "Primary / research / official source available" to R.string.shiftinview_restore_primary_research_official_source_available_0537a091,
        "Primary-source ratio" to R.string.shiftinview_restore_primary_source_ratio_ee1b2eae,
        "Public share saved" to R.string.shiftinview_restore_public_share_saved_a36db136,
        "Publish" to R.string.shiftinview_restore_publish_56564005,
        "Publish once before viewing edit history" to R.string.shiftinview_restore_publish_once_before_viewing_edit_history_0205c171,
        "Question" to R.string.shiftinview_restore_question_002ff598,
        "Reader reactions and assessments are social context only; they never change Signal Score." to R.string.shiftinview_restore_reader_reactions_and_assessments_are_social_context_only_they_ne_2ebc53f1,
        "Relevance" to R.string.shiftinview_restore_relevance_dcb70f52,
        "Reply" to R.string.shiftinview_restore_reply_6c2bb735,
        "Replying to" to R.string.shiftinview_restore_replying_to_dc7ded47,
        "Report" to R.string.shiftinview_restore_report_ee45c303,
        "Research source" to R.string.shiftinview_restore_research_source_52402f2b,
        "Reusable discovery filters with optional new-match alerts." to R.string.shiftinview_restore_reusable_discovery_filters_with_optional_new_match_alerts_0f746886,
        "Run" to R.string.shiftinview_restore_run_b1b39260,
        "Save draft" to R.string.shiftinview_restore_save_draft_4f25637a,
        "Save feed controls" to R.string.shiftinview_restore_save_feed_controls_03103cd9,
        "Save search" to R.string.shiftinview_restore_save_search_1db74771,
        "Saved searches" to R.string.shiftinview_restore_saved_searches_ed1d842d,
        "Secondary source" to R.string.shiftinview_restore_secondary_source_db6042a1,
        "Share a development with context. Community posts are separate from evidence quality." to R.string.shiftinview_restore_share_a_development_with_context_community_posts_are_separate_fr_0b0c28ba,
        "Signal history" to R.string.shiftinview_restore_signal_history_a94f53ea,
        "Source (optional)" to R.string.shiftinview_restore_source_optional_fac19287,
        "Source information unavailable." to R.string.shiftinview_restore_source_information_unavailable_61271560,
        "Source panel" to R.string.shiftinview_restore_source_panel_85a701c9,
        "Source preference" to R.string.shiftinview_restore_source_preference_5478cffd,
        "Source type is a provenance indicator, not a blanket trust score. Preference affects only your ranking." to R.string.shiftinview_restore_source_type_is_a_provenance_indicator_not_a_blanket_trust_score__d707e44c,
        "TODAY’S BRIEF" to R.string.shiftinview_restore_today_s_brief_b4b14e16,
        "Takeaway" to R.string.shiftinview_restore_takeaway_e59a7ab6,
        "Technology reader" to R.string.shiftinview_restore_technology_reader_6d9ca86a,
        "Topic (optional)" to R.string.shiftinview_restore_topic_optional_49355f5d,
        "Tune coverage without changing ShiftInView's evidence or Signal Score." to R.string.shiftinview_restore_tune_coverage_without_changing_shiftinview_s_evidence_or_signal__68ec2a5b,
        "Type @ to mention a reader. Use #hashtags to link a discussion topic." to R.string.shiftinview_restore_type_to_mention_a_reader_use_hashtags_to_link_a_discussion_topic_5af00b25,
        "Unlike" to R.string.shiftinview_restore_unlike_e4fc4092,
        "Update" to R.string.shiftinview_restore_update_fb91e24f,
        "Update note" to R.string.shiftinview_restore_update_note_68882404,
        "Update note when editing (optional)" to R.string.shiftinview_restore_update_note_when_editing_optional_c539b72b,
        "Update post" to R.string.shiftinview_restore_update_post_7b180a84,
        "Update the areas you follow and the interface language." to R.string.shiftinview_restore_update_the_areas_you_follow_and_the_interface_language_0c08c551,
        "Use @mentions for people and #hashtags for discoverable topics." to R.string.shiftinview_restore_use_mentions_for_people_and_hashtags_for_discoverable_topics_9178e042,
        "Use the Android system palette" to R.string.shiftinview_restore_use_the_android_system_palette_bcb6623c,
        "Verified expert" to R.string.shiftinview_restore_verified_expert_1e0f76bd,
        "Verified expertise is a profile credential, not an automatic evidence-quality score." to R.string.shiftinview_restore_verified_expertise_is_a_profile_credential_not_an_automatic_evid_ded04b0b,
        "View saved searches" to R.string.shiftinview_restore_view_saved_searches_e6271dbb,
        "Who published this, what kind of source it is, and what metadata ShiftInView can verify." to R.string.shiftinview_restore_who_published_this_what_kind_of_source_it_is_and_what_metadata_s_8a0e0c5c,
        "With" to R.string.shiftinview_restore_with_564f8c6e,
        "Write a comment" to R.string.shiftinview_restore_write_a_comment_9ea90091,
        "Write a reply" to R.string.shiftinview_restore_write_a_reply_0a58e1d0,
        "Write your note" to R.string.shiftinview_restore_write_your_note_84873e6a,
        "assessments" to R.string.shiftinview_restore_assessments_5305bb0e,
        "credibility" to R.string.shiftinview_restore_credibility_58f9bc98,
        "importance" to R.string.shiftinview_restore_importance_f6fa22a7,
        "indexed articles" to R.string.shiftinview_restore_indexed_articles_388f61c1,
        "items" to R.string.shiftinview_restore_items_7316c8b2,
        "matches a boosted keyword" to R.string.shiftinview_restore_matches_a_boosted_keyword_a9d29fee,
        "matches your local focus" to R.string.shiftinview_restore_matches_your_local_focus_6175c935,
        "preferred source type" to R.string.shiftinview_restore_preferred_source_type_5087a823,
        "primary-source items" to R.string.shiftinview_restore_primary_source_items_add3cccd,
        "useful" to R.string.shiftinview_restore_useful_c4ba45eb,
        "Role or area" to R.string.shiftinview_role_area,
        "Location (optional)" to R.string.shiftinview_location_optional,
        "Interests (up to 6, comma separated)" to R.string.shiftinview_interests_profile,
        "Website URL" to R.string.shiftinview_website_url,
        "GitHub URL" to R.string.shiftinview_github_url,
        "LinkedIn URL" to R.string.shiftinview_linkedin_url,
        "Open GitHub" to R.string.shiftinview_open_github,
        "Open LinkedIn" to R.string.shiftinview_open_linkedin,
        "Could not open link" to R.string.shiftinview_link_open_failed,
        "Allow people to follow me" to R.string.shiftinview_allow_follow,
        "Show my profile in people search" to R.string.shiftinview_profile_discoverable,
        "Show follower and following counts" to R.string.shiftinview_show_follow_counts,
        "Show contribution statistics" to R.string.shiftinview_show_contribution_stats,
        "This reader is not accepting new followers." to R.string.shiftinview_follow_disabled,
        "Open website" to R.string.shiftinview_open_website,
        "Open profile" to R.string.shiftinview_open_profile,
        "Could not open website" to R.string.shiftinview_website_open_failed,
        "Sign in to save" to R.string.shiftinview_sign_in_to_save,
        "More actions" to R.string.shiftinview_more_actions,
        "Your intelligence briefing" to R.string.shiftinview_briefing_title,
        "developments" to R.string.shiftinview_developments,
        "high signal" to R.string.shiftinview_high_signal_lower,
        "topics" to R.string.shiftinview_topics_lower,
        "Open briefing" to R.string.shiftinview_open_briefing,
        "Account security" to R.string.shiftinview_account_security,
        "Email verification and password controls for your signed-in account." to R.string.shiftinview_account_security_detail,
        "Sign in required" to R.string.shiftinview_sign_in_required,
        "Connect a real Firebase account to manage email and password." to R.string.shiftinview_connect_real_account,
        "Email" to R.string.shiftinview_email,
        "No email address" to R.string.shiftinview_no_email,
        "Verified" to R.string.shiftinview_verified,
        "Not verified" to R.string.shiftinview_not_verified,
        "Send verification email" to R.string.shiftinview_send_verification_email,
        "Verification email sent" to R.string.shiftinview_verification_email_sent,
        "Could not send verification email" to R.string.shiftinview_verification_email_failed,
        "Change email" to R.string.shiftinview_change_email,
        "New email" to R.string.shiftinview_new_email,
        "Send verification link" to R.string.shiftinview_send_verification_link,
        "Verification link sent to the new email" to R.string.shiftinview_new_email_link_sent,
        "Could not start email change" to R.string.shiftinview_email_change_failed,
        "Password" to R.string.shiftinview_password,
        "Sensitive changes require your current password to re-authenticate the session." to R.string.shiftinview_sensitive_reauth,
        "Change password" to R.string.shiftinview_change_password,
        "Password change is available for email/password accounts." to R.string.shiftinview_password_provider_only,
        "Current password" to R.string.shiftinview_current_password,
        "New password" to R.string.shiftinview_new_password,
        "Use your current password and a new password of at least 8 characters." to R.string.shiftinview_password_rules,
        "Password updated" to R.string.shiftinview_password_updated,
        "Could not update password" to R.string.shiftinview_password_update_failed,
        "Appearance" to R.string.shiftinview_appearance,
        "Theme" to R.string.shiftinview_theme,
        "System" to R.string.shiftinview_system,
        "Light" to R.string.shiftinview_light,
        "Dark" to R.string.shiftinview_dark,
        "Choose how ShiftInView looks on this device." to R.string.shiftinview_appearance_detail,
        "System follows your phone. Light and Dark stay fixed until you change them." to R.string.shiftinview_appearance_system_detail,
        "Back" to R.string.shiftinview_back,
        "Open tag" to R.string.shiftinview_open_tag,
        "Saved appearance" to R.string.shiftinview_saved_appearance,
        "Cards" to R.string.shiftinview_cards,
        "Compact" to R.string.shiftinview_compact,
        "Headlines" to R.string.shiftinview_headlines,
        "Search people with @handle or browse topics with #tag" to R.string.shiftinview_search_people_or_tags,
        "Social" to R.string.shiftinview_social,
        "Your profile, mentions, notifications and reader connections." to R.string.shiftinview_social_subtitle,
        "Connections means people you follow who also follow you back." to R.string.shiftinview_connections_explained,
        "Pre-release validation status" to R.string.shiftinview_pre_release_status,
        "ShiftInView has not been opened to real users yet. Current fixtures and regression results are synthetic and are used only to test product and data paths before external testing." to R.string.shiftinview_pre_release_detail,
        "Pipeline failures" to R.string.shiftinview_pipeline_failures,
        "Reviewed/provided claim coverage" to R.string.shiftinview_reviewed_claim_coverage,
        "Auto-extracted claim coverage" to R.string.shiftinview_auto_claim_coverage,
        "Grounded auto-extraction" to R.string.shiftinview_grounded_auto_extraction,
        "Low-confidence agreement" to R.string.shiftinview_low_confidence_agreement,
        "Mention a reader" to R.string.shiftinview_mention_reader,
        "Type @ to mention a reader. Mention privacy is enforced before notifications are sent." to R.string.shiftinview_mention_help,
        "You were mentioned here" to R.string.shiftinview_mentioned_here,
        "View reader profile" to R.string.shiftinview_view_reader_profile,
        "You can @mention eligible readers in your note." to R.string.shiftinview_share_mention_help,
        "Mention privacy" to R.string.shiftinview_mention_privacy,
        "Choose who can create a real @mention of you. Disallowed @handles remain plain text and do not notify you." to R.string.shiftinview_mention_privacy_detail,
        "Everyone" to R.string.shiftinview_everyone,
        "Connections only" to R.string.shiftinview_connections_only,
        "Off" to R.string.shiftinview_off,
        "Save mention privacy" to R.string.shiftinview_save_mention_privacy,
        "Mention privacy saved." to R.string.shiftinview_mention_privacy_saved,
        "Could not save mention privacy." to R.string.shiftinview_mention_privacy_failed,
        "You were mentioned" to R.string.shiftinview_you_were_mentioned,
        "mentioned you in a share." to R.string.shiftinview_mentioned_share,
        "mentioned you in a comment." to R.string.shiftinview_mentioned_comment,
        "Social & mentions" to R.string.shiftinview_social_mentions,
        "Your privacy or personalization controls could not be loaded safely. Try again." to R.string.shiftinview_controls_load_failed,
        "Some personalization signals could not be loaded. Ranking is using the available signals." to R.string.shiftinview_personalization_partial,
        "Show more" to R.string.shiftinview_show_more,
        "Show older comments" to R.string.shiftinview_show_older_comments,
        "Searching…" to R.string.shiftinview_searching,
        "No matching developments found." to R.string.shiftinview_no_search_results,
        "Search could not reach ShiftInView data. Check your connection and try again." to R.string.shiftinview_search_failed,
        "Search is showing partial results because one data path could not be reached." to R.string.shiftinview_search_partial,
        "Personalize" to R.string.shiftinview_personalize,
        "Refresh" to R.string.shiftinview_refresh,
        "Refreshing developments…" to R.string.shiftinview_refreshing,
        "Loading older developments…" to R.string.shiftinview_loading_older,
        "You’re caught up with the available development window." to R.string.shiftinview_caught_up_window,
        "Some development details could not be loaded. Showing the available results." to R.string.shiftinview_partial_feed,
        "Developments were found, but article details could not be loaded. Try again." to R.string.shiftinview_article_details_failed,
        "ShiftInView could not load developments. Check your connection and try again." to R.string.shiftinview_load_failed,
        "ShiftInView could not load followed developments. Check your connection and try again." to R.string.shiftinview_following_load_failed,
        "Related to something in your Library" to R.string.shiftinview_related_to_library,
        "From readers you follow" to R.string.shiftinview_from_readers_follow,
        "Shared by" to R.string.shiftinview_shared_by,
        "Social updates" to R.string.shiftinview_social_updates,
        "New follower" to R.string.shiftinview_new_follower,
        "A reader" to R.string.shiftinview_a_reader,
        "followed you." to R.string.shiftinview_followed_you,
        "Disable public profile" to R.string.shiftinview_disable_public_profile,
        "Disable public profile?" to R.string.shiftinview_disable_public_profile_q,
        "Your private Library stays intact. Public shares, comments and reader-follow connections will be removed." to R.string.shiftinview_disable_public_profile_msg,
        "Disable" to R.string.shiftinview_disable,
        "Could not disable public profile" to R.string.shiftinview_could_not_disable_profile,
        "Could not update follow" to R.string.shiftinview_could_not_update_follow,
        "Report or block reader" to R.string.shiftinview_i18n_report_or_block_reader,
        "I'm caught up" to R.string.shiftinview_i18n_im_caught_up,
        "Save summary card" to R.string.shiftinview_i18n_save_summary_card,
        "Share as image" to R.string.shiftinview_i18n_share_as_image,
        "Set up your public profile first" to R.string.shiftinview_i18n_set_up_public_profile_first,
        "following" to R.string.shiftinview_i18n_following_lower,
        "Reading & interaction" to R.string.shiftinview_i18n_reading_interaction,
        "Opened developments, follows, more/less feedback and hidden sources may be used to improve personal ranking." to R.string.shiftinview_i18n_opened_developments_follows_more_less_feedback_and_hidden_sources_may_be_used_to_i,
        "Private controls" to R.string.shiftinview_i18n_private_controls,
        "Blocks, export requests and account preferences stay in user-private paths and are not inputs to global intelligence scores." to R.string.shiftinview_i18n_blocks_export_requests_and_account_preferences_stay_in_user_private_paths_and_are,
        "Aggregate recommendations" to R.string.shiftinview_i18n_aggregate_recommendations,
        "Co-reading relations do not expose individual reader identities and stay hidden below the configured cohort threshold." to R.string.shiftinview_i18n_co_reading_relations_do_not_expose_individual_reader_identities_and_stay_hidden_be,
        "Source content" to R.string.shiftinview_i18n_source_content,
        "Article text belongs to the source publisher. Changing the ShiftInView interface language does not silently rewrite source content." to R.string.shiftinview_i18n_article_text_belongs_to_the_source_publisher_changing_the_shiftinview_interface_la,
        "Your control" to R.string.shiftinview_i18n_your_control,
        "You can manage personalization, request an export and request account deletion." to R.string.shiftinview_i18n_you_can_manage_personalization_request_an_export_and_request_account_deletion,
        "A combination of material novelty, independent evidence and importance rather than raw article volume." to R.string.shiftinview_i18n_a_combination_of_material_novelty_independent_evidence_and_importance_rather_than,
        "Evidence gap" to R.string.shiftinview_i18n_evidence_gap,
        "A missing evidence dimension, such as a primary source or independent confirmation." to R.string.shiftinview_i18n_a_missing_evidence_dimension_such_as_a_primary_source_or_independent_confirmation,
        "An estimate of how many genuinely distinct reporting chains sit behind many published articles." to R.string.shiftinview_i18n_an_estimate_of_how_many_genuinely_distinct_reporting_chains_sit_behind_many_publis,
        "How much materially new structured information appeared relative to total coverage." to R.string.shiftinview_i18n_how_much_materially_new_structured_information_appeared_relative_to_total_coverage,
        "Reconstructs what was known at a past date without leaking later information backward." to R.string.shiftinview_i18n_reconstructs_what_was_known_at_a_past_date_without_leaking_later_information_backw,
        "Distinguishes a short attention spike from repeated evidence of a more structural change." to R.string.shiftinview_i18n_distinguishes_a_short_attention_spike_from_repeated_evidence_of_a_more_structural,
        "OpenAI, Robotics, Quantum Computing…" to R.string.shiftinview_i18n_openai_robotics_quantum_computing,
        "Short explanations of ShiftInView intelligence terms." to R.string.shiftinview_i18n_short_explanations_of_shiftinview_intelligence_terms,
        "A plain-language view of what personalization uses and why." to R.string.shiftinview_i18n_a_plain_language_view_of_what_personalization_uses_and_why,
        "matches your interests" to R.string.shiftinview_i18n_matches_interests,
        "matches what you follow" to R.string.shiftinview_i18n_matches_following,
        "relevant technology development" to R.string.shiftinview_i18n_relevant_technology_development,
        "Forecasts" to R.string.shiftinview_i18n_forecasts_channel,
        "High-signal updates" to R.string.shiftinview_i18n_high_signal_updates,
        "ShiftInView updates" to R.string.shiftinview_i18n_shiftinview_updates,
        "Development actions" to R.string.shiftinview_i18n_development_actions,
        "A calm view of change, evidence and trajectory." to R.string.shiftinview_i18n_entity_calm_view,
        "Momentum" to R.string.shiftinview_i18n_momentum,
        "Since you checked" to R.string.shiftinview_i18n_since_you_checked,
        "Additional context" to R.string.shiftinview_i18n_additional_context,
        "Secondary context, shown only when evidence-backed data exists." to R.string.shiftinview_i18n_secondary_context_evidence,
        "Explore technology ecosystem" to R.string.shiftinview_i18n_explore_technology_ecosystem,
        "Only materially distinct developments appear here." to R.string.shiftinview_i18n_materially_distinct_developments,
        "The timeline builds as evidence-backed developments accumulate." to R.string.shiftinview_i18n_timeline_builds,
        "Deep-dive evidence appears only when structured data exists." to R.string.shiftinview_i18n_deep_dive_structured_only,
        "Attribution coverage" to R.string.shiftinview_i18n_attribution_coverage,
        "What was missing?" to R.string.shiftinview_i18n_what_was_missing,
        "Temporal association; no causal claim" to R.string.shiftinview_i18n_temporal_association_no_causal,
        "For You" to R.string.shiftinview_i18n_for_you,
        "Following" to R.string.shiftinview_i18n_following,
        "Explore" to R.string.shiftinview_i18n_explore,
        "Shifts" to R.string.shiftinview_i18n_shifts,
        "Profile" to R.string.shiftinview_i18n_profile,
        "Development" to R.string.shiftinview_i18n_development,
        "A concise view first. Open a section only when you want the evidence underneath it." to R.string.shiftinview_i18n_cluster_concise_view,
        "Persistence, information yield and attention-versus-information balance." to R.string.shiftinview_i18n_cluster_signal_desc,
        "Material changes, claim history and unresolved questions." to R.string.shiftinview_i18n_cluster_change_desc,
        "No material cross-story change" to R.string.shiftinview_i18n_no_cross_story_change,
        "material changes" to R.string.shiftinview_i18n_material_changes,
        "Independent reporting, evidence gaps and alternative explanations." to R.string.shiftinview_i18n_cluster_evidence_desc,
        "Evidence map still forming" to R.string.shiftinview_i18n_evidence_map_forming,
        "estimated independent chains" to R.string.shiftinview_i18n_estimated_independent_chains,
        "Expectations, trajectory breaks, commitments and impact." to R.string.shiftinview_i18n_cluster_outlook_desc,
        "Trajectory break detected" to R.string.shiftinview_i18n_trajectory_break_detected,
        "No major trajectory break flagged" to R.string.shiftinview_i18n_no_major_trajectory_break,
        "What changed" to R.string.shiftinview_i18n_what_changed,
        "Evidence" to R.string.shiftinview_i18n_evidence,
        "Signal" to R.string.shiftinview_i18n_signal,
        "Outlook" to R.string.shiftinview_i18n_outlook,
        "Change Intelligence" to R.string.shiftinview_i18n_change_intelligence,
        "Evidence Dynamics" to R.string.shiftinview_i18n_evidence_dynamics,
        "Signal Quality" to R.string.shiftinview_i18n_signal_quality,
        "Expectations & Impact" to R.string.shiftinview_i18n_expectations_impact,
        "High signal" to R.string.shiftinview_i18n_high_signal,
        "Developing signal" to R.string.shiftinview_i18n_developing_signal,
        "Early signal" to R.string.shiftinview_i18n_early_signal,
        "Strong confidence" to R.string.shiftinview_i18n_strong_confidence,
        "Moderate confidence" to R.string.shiftinview_i18n_moderate_confidence,
        "Limited confidence" to R.string.shiftinview_i18n_limited_confidence,
        "Primary source" to R.string.shiftinview_i18n_primary_source,
        "More like this" to R.string.shiftinview_i18n_more_like_this,
        "Less like this" to R.string.shiftinview_i18n_less_like_this,
        "Hide this source" to R.string.shiftinview_i18n_hide_this_source,
        "Nothing new yet" to R.string.shiftinview_i18n_nothing_new_yet,
        "Only material developments appear here; repeated coverage is collapsed." to R.string.shiftinview_i18n_material_developments_only,
        "Your feed is intact. Check the connection and try again." to R.string.shiftinview_i18n_feed_intact_retry,
        "source" to R.string.shiftinview_i18n_source_lower,
        "sources" to R.string.shiftinview_i18n_sources_lower,
        "recent" to R.string.shiftinview_i18n_recent_lower,
        "Couldn’t load developments" to R.string.shiftinview_i18n_couldn_t_load_developments,
        "Try again" to R.string.shiftinview_i18n_try_again,
        "Watchlists" to R.string.shiftinview_i18n_watchlists,
        "Custom alerts" to R.string.shiftinview_i18n_custom_alerts,
        "Watch questions" to R.string.shiftinview_i18n_watch_questions,
        "Notifications" to R.string.shiftinview_i18n_notifications,
        "Language" to R.string.shiftinview_i18n_language,
        "Privacy & data use" to R.string.shiftinview_i18n_privacy_data_use,
        "Glossary" to R.string.shiftinview_i18n_glossary,
        "Transparency & methodology" to R.string.shiftinview_i18n_transparency_methodology,
        "Research" to R.string.shiftinview_i18n_research,
        "Personalize" to R.string.shiftinview_i18n_personalize,
        "Account & safety" to R.string.shiftinview_i18n_account_safety,
        "Interests" to R.string.shiftinview_i18n_interests,
        "Blocked users & safety" to R.string.shiftinview_i18n_blocked_users_safety,
        "Privacy, export & account" to R.string.shiftinview_i18n_privacy_export_account,
        "Read original source ↗" to R.string.shiftinview_i18n_read_original_source,
        "Compare coverage across sources" to R.string.shiftinview_i18n_compare_coverage_across_sources,
        "Why it matters" to R.string.shiftinview_i18n_why_it_matters,
        "Readers also explored" to R.string.shiftinview_i18n_readers_also_explored,
        "Related signals" to R.string.shiftinview_i18n_related_signals,
        "Source intelligence" to R.string.shiftinview_i18n_source_intelligence,
        "Corrections & update history" to R.string.shiftinview_i18n_corrections_update_history,
        "Article unavailable." to R.string.shiftinview_i18n_article_unavailable,
        "Development unavailable." to R.string.shiftinview_i18n_development_unavailable,
        "Loading…" to R.string.shiftinview_i18n_loading,
        "Loading evidence…" to R.string.shiftinview_i18n_loading_evidence,
        "Loading source profile…" to R.string.shiftinview_i18n_loading_source_profile,
        "No developments yet" to R.string.shiftinview_i18n_no_developments_yet,
        "Timeline is still forming" to R.string.shiftinview_i18n_timeline_is_still_forming,
        "No verified relationships yet" to R.string.shiftinview_i18n_no_verified_relationships_yet,
        "Catch me up" to R.string.shiftinview_i18n_catch_me_up,
        "Follow" to R.string.shiftinview_i18n_follow,
        "Alert" to R.string.shiftinview_i18n_alert,
        "Watch question" to R.string.shiftinview_i18n_watch_question,
        "Overview" to R.string.shiftinview_i18n_overview,
        "Developments" to R.string.shiftinview_i18n_developments,
        "Timeline" to R.string.shiftinview_i18n_timeline,
        "Ecosystem" to R.string.shiftinview_i18n_ecosystem,
        "Market context" to R.string.shiftinview_i18n_market_context,
        "As‑Of View" to R.string.shiftinview_i18n_as_of_view,
        "Analysis Lens" to R.string.shiftinview_i18n_analysis_lens,
        "Evidence gaps" to R.string.shiftinview_i18n_evidence_gaps,
        "Alternative explanations" to R.string.shiftinview_i18n_alternative_explanations,
        "Narrative evolution" to R.string.shiftinview_i18n_narrative_evolution,
        "Consensus movement" to R.string.shiftinview_i18n_consensus_movement,
        "Source independence" to R.string.shiftinview_i18n_source_independence,
        "Information yield" to R.string.shiftinview_i18n_information_yield,
        "Attention vs information" to R.string.shiftinview_i18n_attention_vs_information,
        "Persistence" to R.string.shiftinview_i18n_persistence,
        "Expected vs observed" to R.string.shiftinview_i18n_expected_vs_observed,
        "Trajectory break" to R.string.shiftinview_i18n_trajectory_break,
        "Commitments & expectation gaps" to R.string.shiftinview_i18n_commitments_expectation_gaps,
        "Evidence-backed impact" to R.string.shiftinview_i18n_evidence_backed_impact,
        "What would change this assessment?" to R.string.shiftinview_i18n_what_would_change_this_assessment,
        "Still unresolved" to R.string.shiftinview_i18n_still_unresolved,
        "Knowledge that needs attention" to R.string.shiftinview_i18n_knowledge_that_needs_attention,
        "Within this development" to R.string.shiftinview_i18n_within_this_development,
        "Across earlier developments" to R.string.shiftinview_i18n_across_earlier_developments,
        "Material changes" to R.string.shiftinview_i18n_material_changes,
        "System default" to R.string.shiftinview_i18n_system_default,
        "English" to R.string.shiftinview_i18n_english,
        "Turkish" to R.string.shiftinview_i18n_turkish,
        "Original source language" to R.string.shiftinview_i18n_original_source_language,
        "Translate on request when available" to R.string.shiftinview_i18n_translate_on_request_when_available,
        "Save" to R.string.shiftinview_i18n_save,
        "Saved" to R.string.shiftinview_i18n_saved,
        "App language" to R.string.shiftinview_i18n_app_language,
        "Article language" to R.string.shiftinview_i18n_article_language,
        "Translate content" to R.string.shiftinview_i18n_translate_content,
        "Translation is not available in this build." to R.string.shiftinview_i18n_translation_is_not_available_in_this_build,
        "How ShiftInView reaches these assessments" to R.string.shiftinview_i18n_how_shiftinview_reaches_these_assessments,
        "Add this development to a Watch Question" to R.string.shiftinview_i18n_add_this_development_to_a_watch_question,
        "Operations" to R.string.shiftinview_i18n_operations,
        "Daily Shift" to R.string.shiftinview_i18n_daily_shift,
        "Weekly Shift" to R.string.shiftinview_i18n_weekly_shift,
        "Your ShiftInView data export is ready" to R.string.shiftinview_i18n_your_shiftinview_data_export_is_ready,
        "Your private export has been prepared." to R.string.shiftinview_i18n_your_private_export_has_been_prepared,
        "You have a new update." to R.string.shiftinview_i18n_you_have_a_new_update,
        "A watched signal changed." to R.string.shiftinview_i18n_a_watched_signal_changed,
        "unique developments worth knowing are ready." to R.string.shiftinview_i18n_unique_developments_worth_knowing_are_ready,
        "Get notified only when a watched signal matches your rule." to R.string.shiftinview_i18n_get_notified_only_when_a_watched_signal_matches_your_rule,
        "Topic" to R.string.shiftinview_i18n_topic,
        "Entity" to R.string.shiftinview_i18n_entity,
        "Any event" to R.string.shiftinview_i18n_any_event,
        "Product Launch" to R.string.shiftinview_i18n_product_launch,
        "Funding" to R.string.shiftinview_i18n_funding,
        "Acquisition" to R.string.shiftinview_i18n_acquisition,
        "Regulation" to R.string.shiftinview_i18n_regulation,
        "Security Incident" to R.string.shiftinview_i18n_security_incident,
        "Partnership" to R.string.shiftinview_i18n_partnership,
        "Benchmark" to R.string.shiftinview_i18n_benchmark,
        "Leadership Change" to R.string.shiftinview_i18n_leadership_change,
        "High-signal only" to R.string.shiftinview_i18n_high_signal_only,
        "Create alert" to R.string.shiftinview_i18n_create_alert,
        "Alert created." to R.string.shiftinview_i18n_alert_created,
        "Active alerts" to R.string.shiftinview_i18n_active_alerts,
        "high signal" to R.string.shiftinview_i18n_high_signal_2,
        "Tap to delete" to R.string.shiftinview_i18n_tap_to_delete,
        "What should ShiftInView watch for you?" to R.string.shiftinview_i18n_what_should_shiftinview_watch_for_you,
        "Choose a few areas. You can change these later." to R.string.shiftinview_i18n_choose_a_few_areas_you_can_change_these_later,
        "Artificial Intelligence" to R.string.shiftinview_i18n_artificial_intelligence,
        "Cybersecurity" to R.string.shiftinview_i18n_cybersecurity,
        "Robotics" to R.string.shiftinview_i18n_robotics,
        "Semiconductors" to R.string.shiftinview_i18n_semiconductors,
        "Quantum Computing" to R.string.shiftinview_i18n_quantum_computing,
        "Space Technology" to R.string.shiftinview_i18n_space_technology,
        "Biotechnology" to R.string.shiftinview_i18n_biotechnology,
        "Climate Tech" to R.string.shiftinview_i18n_climate_tech,
        "Developer Tools" to R.string.shiftinview_i18n_developer_tools,
        "Startups" to R.string.shiftinview_i18n_startups,
        "Save interests" to R.string.shiftinview_i18n_save_interests,
        "Choose at least one topic." to R.string.shiftinview_i18n_choose_at_least_one_topic,
        "Interests saved." to R.string.shiftinview_i18n_interests_saved,
        "A finite briefing of the most important recent developments." to R.string.shiftinview_i18n_a_finite_briefing_of_the_most_important_recent_developments,
        "Not enough recent evidence yet." to R.string.shiftinview_i18n_not_enough_recent_evidence_yet,
        "high-signal developments define the recent story around" to R.string.shiftinview_i18n_high_signal_developments_define_the_recent_story_around,
        "Open development" to R.string.shiftinview_i18n_open_development,
        "Evidence-backed relationships around this entity. Relationships are temporal and may expire as evidence changes." to R.string.shiftinview_i18n_evidence_backed_relationships_around_this_entity_relationships_are_tem,
        "No verified relationship map yet" to R.string.shiftinview_i18n_no_verified_relationship_map_yet,
        "ShiftInView only draws relationships that carry explicit structured evidence. It will not invent a graph to fill the screen." to R.string.shiftinview_i18n_shiftinview_only_draws_relationships_that_carry_explicit_structured_ev,
        "Relationship evidence" to R.string.shiftinview_i18n_relationship_evidence,
        "evidence item(s)" to R.string.shiftinview_i18n_evidence_item_s,
        "Observed market movement around a development. This is temporal context, not a causal claim or investment advice." to R.string.shiftinview_i18n_observed_market_movement_around_a_development_this_is_temporal_context,
        "No market context attached" to R.string.shiftinview_i18n_no_market_context_attached,
        "ShiftInView only shows market observations supplied by an approved data source. It will not infer a price reaction from a headline." to R.string.shiftinview_i18n_shiftinview_only_shows_market_observations_supplied_by_an_approved_dat,
        "Movement unavailable" to R.string.shiftinview_i18n_movement_unavailable,
        "Market observation" to R.string.shiftinview_i18n_market_observation,
        "Quality & methodology" to R.string.shiftinview_i18n_quality_methodology,
        "Measured system health. No benchmark claim is shown until a labeled evaluation dataset exists." to R.string.shiftinview_i18n_measured_system_health_no_benchmark_claim_is_shown_until_a_labeled_eva,
        "Intelligence pipeline" to R.string.shiftinview_i18n_intelligence_pipeline,
        "Loading quality telemetry…" to R.string.shiftinview_i18n_loading_quality_telemetry,
        "Quality telemetry has not been generated yet." to R.string.shiftinview_i18n_quality_telemetry_has_not_been_generated_yet,
        "Pipeline coverage" to R.string.shiftinview_i18n_pipeline_coverage,
        "Structured-claim coverage" to R.string.shiftinview_i18n_structured_claim_coverage,
        "Primary/research coverage" to R.string.shiftinview_i18n_primary_research_coverage,
        "Clusters needing review" to R.string.shiftinview_i18n_clusters_needing_review,
        "Clusters with primary source" to R.string.shiftinview_i18n_clusters_with_primary_source,
        "Clusters with comparable consensus" to R.string.shiftinview_i18n_clusters_with_comparable_consensus,
        "Mean source transparency" to R.string.shiftinview_i18n_mean_source_transparency,
        "Signal model" to R.string.shiftinview_i18n_signal_model,
        "Cluster model" to R.string.shiftinview_i18n_cluster_model,
        "Forecast calibration" to R.string.shiftinview_i18n_forecast_calibration,
        "Loading forecast calibration…" to R.string.shiftinview_i18n_loading_forecast_calibration,
        "No resolved standardized forecasts yet. ShiftInView will not claim forecast skill without resolved outcomes." to R.string.shiftinview_i18n_no_resolved_standardized_forecasts_yet_shiftinview_will_not_claim_fore,
        "Resolved forecasts" to R.string.shiftinview_i18n_resolved_forecasts,
        "Brier score" to R.string.shiftinview_i18n_brier_score,
        "lower is better" to R.string.shiftinview_i18n_lower_is_better,
        "Mean predicted probability" to R.string.shiftinview_i18n_mean_predicted_probability,
        "Observed base rate" to R.string.shiftinview_i18n_observed_base_rate,
        "Evaluation rule" to R.string.shiftinview_i18n_evaluation_rule,
        "Clustering precision/recall/F1 belongs in the portfolio only after running the included evaluator on a human-labeled dataset. Synthetic smoke fixtures are never reported as benchmark results." to R.string.shiftinview_i18n_clustering_precision_recall_f1_belongs_in_the_portfolio_only_after_run,
        "Build focused views such as AI Race or Chips." to R.string.shiftinview_i18n_build_focused_views_such_as_ai_race_or_chips,
        "Watchlist name" to R.string.shiftinview_i18n_watchlist_name,
        "Topics, comma-separated" to R.string.shiftinview_i18n_topics_comma_separated,
        "Entities, comma-separated" to R.string.shiftinview_i18n_entities_comma_separated,
        "Create watchlist" to R.string.shiftinview_i18n_create_watchlist,
        "Watchlist" to R.string.shiftinview_i18n_watchlist,
        "A focused high-signal feed." to R.string.shiftinview_i18n_a_focused_high_signal_feed,
        "Shift briefing" to R.string.shiftinview_i18n_shift_briefing,
        "What happened and why it matters, without an endless feed." to R.string.shiftinview_i18n_what_happened_and_why_it_matters_without_an_endless_feed,
        "Topics and entities you explicitly follow." to R.string.shiftinview_i18n_topics_and_entities_you_explicitly_follow,
        "NVIDIA or Humanoid Robotics" to R.string.shiftinview_i18n_nvidia_or_humanoid_robotics,
        "Unfollow" to R.string.shiftinview_i18n_unfollow,
        "Safety" to R.string.shiftinview_i18n_safety,
        "Reports are attached to the item you opened; no internal IDs need to be typed." to R.string.shiftinview_i18n_reports_are_attached_to_the_item_you_opened_no_internal_ids_need_to_be,
        "Reporting" to R.string.shiftinview_i18n_reporting,
        "Spam" to R.string.shiftinview_i18n_spam,
        "Harassment" to R.string.shiftinview_i18n_harassment,
        "Misinformation" to R.string.shiftinview_i18n_misinformation,
        "Hate or abuse" to R.string.shiftinview_i18n_hate_or_abuse,
        "Privacy" to R.string.shiftinview_i18n_privacy,
        "Other" to R.string.shiftinview_i18n_other,
        "Optional details" to R.string.shiftinview_i18n_optional_details,
        "Submit report" to R.string.shiftinview_i18n_submit_report,
        "Sign in first." to R.string.shiftinview_i18n_sign_in_first,
        "Report submitted." to R.string.shiftinview_i18n_report_submitted,
        "Could not submit report." to R.string.shiftinview_i18n_could_not_submit_report,
        "Block this user" to R.string.shiftinview_i18n_block_this_user,
        "User blocked." to R.string.shiftinview_i18n_user_blocked,
        "Open the report action from a development or user context. Your blocked-user list is still available below." to R.string.shiftinview_i18n_open_the_report_action_from_a_development_or_user_context_your_blocked,
        "Blocked users" to R.string.shiftinview_i18n_blocked_users,
        "No blocked users." to R.string.shiftinview_i18n_no_blocked_users,
        "Unblock" to R.string.shiftinview_i18n_unblock,
        "Privacy & account" to R.string.shiftinview_i18n_privacy_account,
        "Notification control, downloadable private export and account deletion." to R.string.shiftinview_i18n_notification_control_downloadable_private_export_and_account_deletion,
        "Push notifications" to R.string.shiftinview_i18n_push_notifications,
        "Breaking / high-signal updates" to R.string.shiftinview_i18n_breaking_high_signal_updates,
        "Research room updates" to R.string.shiftinview_i18n_research_room_updates,
        "Forecast resolution updates" to R.string.shiftinview_i18n_forecast_resolution_updates,
        "Quiet hours" to R.string.shiftinview_i18n_quiet_hours,
        "Quiet start (HH:mm)" to R.string.shiftinview_i18n_quiet_start_hh_mm,
        "Quiet end (HH:mm)" to R.string.shiftinview_i18n_quiet_end_hh_mm,
        "Save notification preferences" to R.string.shiftinview_i18n_save_notification_preferences,
        "Your data" to R.string.shiftinview_i18n_your_data,
        "Co-reading uses cohort-level aggregate relationships; your personal reading history stays private." to R.string.shiftinview_i18n_co_reading_uses_cohort_level_aggregate_relationships_your_personal_rea,
        "Prepare a fresh data export" to R.string.shiftinview_i18n_prepare_a_fresh_data_export,
        "Export queued." to R.string.shiftinview_i18n_export_queued,
        "Could not queue export." to R.string.shiftinview_i18n_could_not_queue_export,
        "Ready exports" to R.string.shiftinview_i18n_ready_exports,
        "No ready export yet." to R.string.shiftinview_i18n_no_ready_export_yet,
        "Download" to R.string.shiftinview_i18n_download,
        "Could not load export." to R.string.shiftinview_i18n_could_not_load_export,
        "Delete my account and app data" to R.string.shiftinview_i18n_delete_my_account_and_app_data,
        "Export saved." to R.string.shiftinview_i18n_export_saved,
        "Could not save export." to R.string.shiftinview_i18n_could_not_save_export,
        "Sign in to manage account settings." to R.string.shiftinview_i18n_sign_in_to_manage_account_settings,
        "Use HH:mm." to R.string.shiftinview_i18n_use_hh_mm,
        "Preferences saved." to R.string.shiftinview_i18n_preferences_saved,
        "Could not save." to R.string.shiftinview_i18n_could_not_save,
        "Delete account?" to R.string.shiftinview_i18n_delete_account,
        "This queues irreversible deletion of your ShiftInView account and private app data." to R.string.shiftinview_i18n_this_queues_irreversible_deletion_of_your_shiftinview_account_and_priv,
        "Cancel" to R.string.shiftinview_i18n_cancel,
        "Delete" to R.string.shiftinview_i18n_delete,
        "Deletion queued and you have been signed out." to R.string.shiftinview_i18n_deletion_queued_and_you_have_been_signed_out,
        "Could not queue deletion." to R.string.shiftinview_i18n_could_not_queue_deletion,
        "As‑Of View · Hindsight Guard" to R.string.shiftinview_i18n_as_of_view_hindsight_guard,
        "Reconstructs only the knowledge state ShiftInView had captured by a selected date. Later evidence is not backfilled into old snapshots. Historical coverage begins when snapshot capture is available." to R.string.shiftinview_i18n_reconstructs_only_the_knowledge_state_shiftinview_had_captured_by_a_se,
        "Choose historical date" to R.string.shiftinview_i18n_choose_historical_date,
        "No As‑Of snapshots yet. They accumulate as this development receives new evidence." to R.string.shiftinview_i18n_no_as_of_snapshots_yet_they_accumulate_as_this_development_receives_ne,
        "No captured knowledge state existed by this date." to R.string.shiftinview_i18n_no_captured_knowledge_state_existed_by_this_date,
        "THEN" to R.string.shiftinview_i18n_then,
        "NOW" to R.string.shiftinview_i18n_now,
        "WHAT CHANGED SINCE THEN" to R.string.shiftinview_i18n_what_changed_since_then,
        "Sources" to R.string.shiftinview_i18n_sources,
        "Independent chains" to R.string.shiftinview_i18n_independent_chains,
        "Open questions" to R.string.shiftinview_i18n_open_questions,
        "Consensus" to R.string.shiftinview_i18n_consensus,
        "Noise" to R.string.shiftinview_i18n_noise,
        "Unresolved questions" to R.string.shiftinview_i18n_unresolved_questions,
        "Balanced stays default. A lens changes evidence emphasis, not facts or ranking." to R.string.shiftinview_i18n_balanced_stays_default_a_lens_changes_evidence_emphasis_not_facts_or_r,
        "Balanced" to R.string.shiftinview_i18n_balanced,
        "Opportunities" to R.string.shiftinview_i18n_opportunities,
        "Risks" to R.string.shiftinview_i18n_risks,
        "Technical" to R.string.shiftinview_i18n_technical,
        "Business" to R.string.shiftinview_i18n_business,
        "Regulatory" to R.string.shiftinview_i18n_regulatory,
        "No structured evidence is available for this lens." to R.string.shiftinview_i18n_no_structured_evidence_is_available_for_this_lens,
        "Watch Questions" to R.string.shiftinview_i18n_watch_questions,
        "Track a question over time and link developments as supporting, challenging or contextual evidence. This is a private research workspace, not crowd voting." to R.string.shiftinview_i18n_track_a_question_over_time_and_link_developments_as_supporting_challen,
        "Question to track" to R.string.shiftinview_i18n_question_to_track,
        "Question about" to R.string.shiftinview_i18n_question_about,
        "Create watch question" to R.string.shiftinview_i18n_create_watch_question,
        "No watch questions yet." to R.string.shiftinview_i18n_no_watch_questions_yet,
        "Research question" to R.string.shiftinview_i18n_research_question,
        "Supporting" to R.string.shiftinview_i18n_supporting,
        "Challenging" to R.string.shiftinview_i18n_challenging,
        "Context" to R.string.shiftinview_i18n_context,
        "Added as supporting evidence." to R.string.shiftinview_i18n_added_as_supporting_evidence,
        "Added as challenging evidence." to R.string.shiftinview_i18n_added_as_challenging_evidence,
        "Added as context evidence." to R.string.shiftinview_i18n_added_as_context_evidence,
        "How ShiftInView separates observation from inference." to R.string.shiftinview_i18n_how_shiftinview_separates_observation_from_inference,
        "Signal labels" to R.string.shiftinview_i18n_signal_labels,
        "High/Developing/Early Signal are user-facing bands. Raw scores and model versions remain available for evaluation, not as claims of scientific certainty." to R.string.shiftinview_i18n_high_developing_early_signal_are_user_facing_bands_raw_scores_and_mode,
        "Source independence methodology" to R.string.shiftinview_i18n_source_independence_methodology,
        "Estimated from explicit attribution, syndication and upstream-source metadata. It is not a prestige or trust score." to R.string.shiftinview_i18n_estimated_from_explicit_attribution_syndication_and_upstream_source_me,
        "Evidence gaps methodology" to R.string.shiftinview_i18n_evidence_gaps_methodology,
        "Missing evidence dimensions such as primary documentation, independent confirmation or technical validation. They are not political-bias labels." to R.string.shiftinview_i18n_missing_evidence_dimensions_such_as_primary_documentation_independent_,
        "Alternative explanations methodology" to R.string.shiftinview_i18n_alternative_explanations_methodology,
        "Shown only when an explanation and linked supporting/challenging evidence are explicitly structured. ShiftInView does not invent causes." to R.string.shiftinview_i18n_shown_only_when_an_explanation_and_linked_supporting_challenging_evide,
        "Historical views" to R.string.shiftinview_i18n_historical_views,
        "As‑Of states are immutable snapshots. Later evidence is not leaked backward into past assessments." to R.string.shiftinview_i18n_as_of_states_are_immutable_snapshots_later_evidence_is_not_leaked_back,
        "Longitudinal consistency" to R.string.shiftinview_i18n_longitudinal_consistency,
        "Compares related claims across earlier developments. A changed target, number or statement is not automatically an error or deception." to R.string.shiftinview_i18n_compares_related_claims_across_earlier_developments_a_changed_target_n,
        "Forecasts methodology" to R.string.shiftinview_i18n_forecasts_methodology,
        "Probabilistic forecasts are evaluated after resolution with calibration metrics such as Brier score." to R.string.shiftinview_i18n_probabilistic_forecasts_are_evaluated_after_resolution_with_calibratio,
        "Open the exact development, digest, research update or export that generated the notification." to R.string.shiftinview_i18n_open_the_exact_development_digest_research_update_or_export_that_gener,
        "Sign in to view notifications." to R.string.shiftinview_i18n_sign_in_to_view_notifications,
        "No notifications yet." to R.string.shiftinview_i18n_no_notifications_yet,
        "Research & saved tools" to R.string.shiftinview_i18n_research_saved_tools,
        "Existing ShiftInView capabilities, now reachable from the main product experience." to R.string.shiftinview_i18n_existing_shiftinview_capabilities_now_reachable_from_the_main_product_,
        "Saved & Collections" to R.string.shiftinview_i18n_saved_collections,
        "Advanced Search" to R.string.shiftinview_i18n_advanced_search,
        "Research Rooms" to R.string.shiftinview_i18n_research_rooms,
        "Forecast Ledger" to R.string.shiftinview_i18n_forecast_ledger,
        "Claim–Evidence Map" to R.string.shiftinview_i18n_claim_evidence_map,
        "Translation" to R.string.shiftinview_i18n_translation,
        "No legacy modules were detected in this project copy. They will appear automatically when their Activity classes are present." to R.string.shiftinview_i18n_no_legacy_modules_were_detected_in_this_project_copy_they_will_appear_,
        "Source URL is unavailable or unsafe." to R.string.shiftinview_i18n_source_url_is_unavailable_or_unsafe,
        "Could not open source." to R.string.shiftinview_i18n_could_not_open_source,
        "Daily & Weekly Shift" to R.string.shiftinview_i18n_daily_weekly_shift,
        "Delivery hour (0–23)" to R.string.shiftinview_i18n_delivery_hour,
        "Finite briefings built from unique developments and delivered at your preferred local hour." to R.string.shiftinview_i18n_finite_briefings,
        "Preferences, research tools and account controls." to R.string.shiftinview_i18n_preferences_research_account,
        "Recent digests" to R.string.shiftinview_i18n_recent_digests,
        "Save preferences" to R.string.shiftinview_i18n_save_preferences,
        "Search ShiftInView" to R.string.shiftinview_i18n_search_shiftinview,
        "Search companies, technologies, developments, research and sources." to R.string.shiftinview_i18n_search_companies,
        "Time zone: {zone}" to R.string.shiftinview_i18n_time_zone_template,
        "Trending now" to R.string.shiftinview_i18n_trending_now,
        "Your ShiftInView" to R.string.shiftinview_i18n_your_shiftinview,
        "What changed, why it matters, and where it is going." to R.string.shiftinview_i18n_feed_promise,
        "Unique developments connected to topics and entities you follow." to R.string.shiftinview_i18n_following_promise,
        "Control what ShiftInView watches and how it reaches you." to R.string.shiftinview_i18n_personalize_subtitle,
        "Deeper tools stay available without crowding the main loop." to R.string.shiftinview_i18n_research_subtitle,
        "Private controls live together." to R.string.shiftinview_i18n_account_subtitle,
        "Enter an hour from 0 to 23." to R.string.shiftinview_i18n_enter_hour,
        "Could not save" to R.string.shiftinview_i18n_could_not_save,
        "Context, evidence, corrections and the original reporting." to R.string.shiftinview_article_context_subtitle,
        "Not enough evidence for a reliable analysis yet." to R.string.shiftinview_insight_not_enough_evidence,
        "What happened" to R.string.shiftinview_what_happened,
        "What changes" to R.string.shiftinview_what_changes,
        "What to watch next" to R.string.shiftinview_what_to_watch_next,
        "Evidence items" to R.string.shiftinview_evidence_items,
        "Source transparency" to R.string.shiftinview_source_transparency,
        "No meaningful post-publication changes recorded." to R.string.shiftinview_no_post_publication_changes,
        "Updated fields" to R.string.shiftinview_updated_fields,
        "supporting" to R.string.shiftinview_supporting_lower,
        "challenging" to R.string.shiftinview_challenging_lower,
        "The app interface language is separate from source-content language." to R.string.shiftinview_interface_vs_content_language,
        "Opened from an update notification. What changed is shown first." to R.string.shiftinview_opened_from_an_update_notification_what_changed,
        "Keep a development so you can find it again later. Saving does not subscribe you to future updates." to R.string.shiftinview_keep_a_development_so_you_can_find,
        "Subscribe to future developments about a topic or entity." to R.string.shiftinview_subscribe_to_future_developments_about_a_topic,
        "Watch Question" to R.string.shiftinview_watch_question,
        "Collect supporting, challenging and contextual evidence around a research question." to R.string.shiftinview_collect_supporting_challenging_and_contextual_evidence,
        "Choose an existing collection or create a new one." to R.string.shiftinview_choose_an_existing_collection_or_create_a,
        "New collection name" to R.string.shiftinview_new_collection_name,
        "Create & add" to R.string.shiftinview_create_add,
        "Delete collection" to R.string.shiftinview_delete_collection,
        "Remove from collection" to R.string.shiftinview_remove_from_collection,
        "Delete collection?" to R.string.shiftinview_delete_collection_2,
        "Saved developments remain in Saved; only this collection is removed." to R.string.shiftinview_saved_developments_remain_in_saved_only_this,
        "Could not delete collection" to R.string.shiftinview_could_not_delete_collection,
        "Clear recently viewed" to R.string.shiftinview_clear_recently_viewed,
        "Continue where you left off" to R.string.shiftinview_continue_where_you_left_off,
        "Private library" to R.string.shiftinview_private_library,
        "Saved developments, collections and recently viewed history are private to your account and do not change global intelligence scores." to R.string.shiftinview_saved_developments_collections_and_recently_viewed,
        "Link copied" to R.string.shiftinview_link_copied,
        "Share development" to R.string.shiftinview_share_development,
        "Save development" to R.string.shiftinview_save_development,
        "Add to collection" to R.string.shiftinview_add_to_collection,
        "Share" to R.string.shiftinview_share,
        "Copy link" to R.string.shiftinview_copy_link,
        "Library" to R.string.shiftinview_library,
        "Saved developments, collections and your recent viewing history." to R.string.shiftinview_saved_developments_collections_and_your_recent,
        "Collections" to R.string.shiftinview_collections,
        "Recently viewed" to R.string.shiftinview_recently_viewed,
        "Loading saved developments…" to R.string.shiftinview_loading_saved_developments,
        "Nothing saved yet" to R.string.shiftinview_nothing_saved_yet,
        "Save a development to find it here later." to R.string.shiftinview_save_a_development_to_find_it_here,
        "Loading recent developments…" to R.string.shiftinview_loading_recent_developments,
        "No recent developments yet" to R.string.shiftinview_no_recent_developments_yet,
        "Developments you open will appear here." to R.string.shiftinview_developments_you_open_will_appear_here,
        "Collection name" to R.string.shiftinview_collection_name,
        "Create collection" to R.string.shiftinview_create_collection,
        "Could not create collection" to R.string.shiftinview_could_not_create_collection,
        "No collections yet." to R.string.shiftinview_no_collections_yet,
        "Remove from saved" to R.string.shiftinview_remove_from_saved,
        "Collection" to R.string.shiftinview_collection,
        "Developments saved to this collection." to R.string.shiftinview_developments_saved_to_this_collection,
        "This collection is empty." to R.string.shiftinview_collection_is_empty,
        "Choose where to keep this development." to R.string.shiftinview_choose_where_to_keep_this_development,
        "Create a collection in Library first." to R.string.shiftinview_create_a_collection_in_library_first,
        "Added to collection" to R.string.shiftinview_added_to_collection,
        "Could not add to collection" to R.string.shiftinview_could_not_add_to_collection,
        "Choose how much context you want. Every mode covers the same period." to R.string.shiftinview_choose_how_much_context_you_want_every,
        "Time period" to R.string.shiftinview_time_period,
        "Briefing depth" to R.string.shiftinview_briefing_depth,
        "All modes cover the same period. Shorter modes show fewer, higher-priority developments." to R.string.shiftinview_all_modes_cover_the_same_period_shorter,
        "Building your catch-up…" to R.string.shiftinview_building_your_catch_up,
        "Since last visit" to R.string.shiftinview_since_last_visit,
        "Quick · ~1 min" to R.string.shiftinview_quick_1_min,
        "Standard · ~3 min" to R.string.shiftinview_standard_3_min,
        "Deep · ~5–7 min" to R.string.shiftinview_deep_57_min,
        "Only the most important developments. Fewer items, minimal detail." to R.string.shiftinview_only_the_most_important_developments_fewer_items,
        "A balanced catch-up with more developments and key context." to R.string.shiftinview_balanced_catch_up_with_more_developments_and,
        "The broadest catch-up with more developments, evidence context and what to watch." to R.string.shiftinview_broadest_catch_up_with_more_developments_evidence,
        "No meaningful developments in this period." to R.string.shiftinview_no_meaningful_developments_in_this_period,
        "Showing {shown} of {total} meaningful developments." to R.string.shiftinview_showing_shown_of_total_meaningful_developments,
        "Updated since you last viewed" to R.string.shiftinview_updated_since_you_last_viewed,
        "{count} meaningful update(s) arrived since your previous view." to R.string.shiftinview_count_meaningful_update_s_arrived_since_your,
        "Recommendation controls" to R.string.shiftinview_recommendation_controls,
        "Review hidden sources and reset learned recommendation tuning without deleting your follows or saved items." to R.string.shiftinview_review_hidden_sources_and_reset_learned_recommendation,
        "Hidden sources" to R.string.shiftinview_hidden_sources,
        "Recommendation tuning" to R.string.shiftinview_recommendation_tuning,
        "Resetting tuning clears More/Less feedback only. Interests, follows, saved items and hidden sources are kept." to R.string.shiftinview_resetting_tuning_clears_more_less_feedback_only,
        "Reset recommendation tuning" to R.string.shiftinview_reset_recommendation_tuning,
        "Recommendation tuning reset" to R.string.shiftinview_recommendation_tuning_reset,
        "Could not reset recommendations" to R.string.shiftinview_could_not_reset_recommendations,
        "No hidden sources." to R.string.shiftinview_no_hidden_sources,
        "Tap to unhide" to R.string.shiftinview_tap_to_unhide,
        "Set up ShiftInView" to R.string.shiftinview_set_up_shiftinview,
        "Pick your app language and a few areas to start. You can change both later." to R.string.shiftinview_pick_your_app_language_and_a_few,
        "The ShiftInView interface follows this language. Original source articles keep their source language." to R.string.shiftinview_shiftinview_interface_follows_this_language_original,
        "Choose 3–5 areas for a useful first feed. You can follow more later." to R.string.shiftinview_choose_35_areas_for_a_useful_first,
        "Start my feed" to R.string.shiftinview_start_my_feed,
        "Choose 3 to 5 topics." to R.string.shiftinview_choose_3_to_5_topics,
        "Source actions" to R.string.shiftinview_source_actions,
        "One briefing engine, with the amount of detail you choose." to R.string.shiftinview_one_briefing_engine_with_the_amount_of,
        "Changing depth changes how much detail is shown, not the digest period." to R.string.shiftinview_changing_depth_changes_how_much_detail_is,
        "Share summary card" to R.string.shiftinview_share_summary_card,
        "Could not save image" to R.string.shiftinview_could_not_save_image,
        "Summary card saved" to R.string.shiftinview_summary_card_saved,
        "Original source link copied" to R.string.shiftinview_original_source_link_copied,
        "Beta ShiftInView link copied" to R.string.shiftinview_beta_shiftinview_link_copied,
        "In beta, shared links use the original source so they work for everyone." to R.string.shiftinview_in_beta_shared_links_use_the_original,
        "Undo" to R.string.shiftinview_undo,
        "Notify me only if this changes meaningfully" to R.string.shiftinview_notify_me_only_if_this_changes_meaningfully,
        "Meaningful-change alerts enabled" to R.string.shiftinview_meaningful_change_alerts_enabled,
        "Mute this topic for 7 days" to R.string.shiftinview_mute_this_topic_for_7_days,
        "Topic muted for 7 days" to R.string.shiftinview_topic_muted_for_7_days,
        "Updated since you saved this" to R.string.shiftinview_updated_since_you_saved_this,
        "Note" to R.string.shiftinview_note,
        "Add or edit note" to R.string.shiftinview_add_or_edit_note,
        "Private note" to R.string.shiftinview_private_note,
        "Remove" to R.string.shiftinview_remove,
        "Listen to briefing" to R.string.shiftinview_listen_to_briefing,
        "I\"m caught up" to R.string.shiftinview_i_m_caught_up,
        "Catch-up baseline updated" to R.string.shiftinview_catch_up_baseline_updated,
        "{count} meaningful change(s) since your previous view." to R.string.shiftinview_count_meaningful_change_s_since_your_previous,
        "Latest meaningful change" to R.string.shiftinview_latest_meaningful_change,
        "Removed from saved" to R.string.shiftinview_removed_from_saved,
        "Meaningful-change alerts" to R.string.shiftinview_meaningful_change_alerts,
        "Meaningful-change alerts disabled" to R.string.shiftinview_meaningful_change_alerts_disabled,
        "Muted topics" to R.string.shiftinview_muted_topics,
        "No muted topics." to R.string.shiftinview_no_muted_topics,
        "Tap to unmute" to R.string.shiftinview_tap_to_unmute,
        "Auto-translated" to R.string.shiftinview_auto_translated,
        "A correction materially changed the development." to R.string.shiftinview_correction_materially_changed_the_development,
        "A tracked claim changed materially." to R.string.shiftinview_tracked_claim_changed_materially,
        "An expectation or unresolved question changed status." to R.string.shiftinview_expectation_or_unresolved_question_changed_status,
        "Materially new information was added." to R.string.shiftinview_materially_new_information_was_added,
        "Source hidden" to R.string.shiftinview_source_hidden,
        "Mute this topic…" to R.string.shiftinview_mute_this_topic,
        "7 days" to R.string.shiftinview_text_7_days,
        "30 days" to R.string.shiftinview_text_30_days,
        "Until I unmute" to R.string.shiftinview_until_i_unmute,
        "Topic muted for 30 days" to R.string.shiftinview_topic_muted_for_30_days,
        "Topic muted" to R.string.shiftinview_topic_muted,
        "Beta app link: the recipient needs ShiftInView installed." to R.string.shiftinview_beta_app_link_the_recipient_needs_shiftinview,
        "Shared summary" to R.string.shiftinview_shared_summary,
        "Needs your attention" to R.string.shiftinview_needs_your_attention,
        "A saved development changed materially" to R.string.shiftinview_saved_development_changed_materially,
        "From your Library: a current development changes the picture" to R.string.shiftinview_from_your_library_a_current_development_changes,
        "Search Library" to R.string.shiftinview_search_library,
        "Recently saved" to R.string.shiftinview_recently_saved,
        "Recently updated" to R.string.shiftinview_recently_updated,
        "Highest signal" to R.string.shiftinview_highest_signal,
        "Changed since saved" to R.string.shiftinview_changed_since_saved,
        "Your Library will build as you use ShiftInView." to R.string.shiftinview_library_will_build_as_you_use_shiftinview,
        "Try a different search." to R.string.shiftinview_try_a_different_search,
        "Public" to R.string.shiftinview_public,
        "Shared" to R.string.shiftinview_shared,
        "Private" to R.string.shiftinview_private,
        "Public profile" to R.string.shiftinview_public_profile,
        "Offline briefs" to R.string.shiftinview_offline_briefs,
        "Public identity, collections and shared developments." to R.string.shiftinview_public_identity_collections_and_shared_developments,
        "followers" to R.string.shiftinview_followers,
        "public shares" to R.string.shiftinview_public_shares,
        "Set up your public profile" to R.string.shiftinview_set_up_your_public_profile,
        "Choose a display name and handle before sharing publicly." to R.string.shiftinview_choose_a_display_name_and_handle_before,
        "Set up" to R.string.shiftinview_set_up,
        "Profile unavailable" to R.string.shiftinview_profile_unavailable,
        "This reader has not created a public profile." to R.string.shiftinview_reader_has_not_created_a_public_profile,
        "Public collections" to R.string.shiftinview_public_collections,
        "No public collections yet." to R.string.shiftinview_no_public_collections_yet,
        "Shared developments" to R.string.shiftinview_shared_developments,
        "No public shares yet." to R.string.shiftinview_no_public_shares_yet,
        "Edit public profile" to R.string.shiftinview_edit_public_profile,
        "Follow reader" to R.string.shiftinview_follow_reader,
        "Display name" to R.string.shiftinview_display_name,
        "Bio" to R.string.shiftinview_bio,
        "Reader connections are social context and do not affect evidence scoring." to R.string.shiftinview_reader_connections_are_social_context_and_do,
        "No readers yet." to R.string.shiftinview_no_readers_yet,
        "Discussion" to R.string.shiftinview_discussion,
        "Reader discussion is separate from evidence and never changes Signal Score." to R.string.shiftinview_reader_discussion_is_separate_from_evidence_and,
        "Add a comment" to R.string.shiftinview_add_a_comment,
        "Post comment" to R.string.shiftinview_post_comment,
        "Could not post comment" to R.string.shiftinview_could_not_post_comment,
        "No comments yet." to R.string.shiftinview_no_comments_yet,
        "Delete comment" to R.string.shiftinview_delete_comment,
        "Report comment" to R.string.shiftinview_report_comment,
        "Share on your profile" to R.string.shiftinview_share_on_your_profile,
        "Public shares show reader interest, not evidence quality." to R.string.shiftinview_public_shares_show_reader_interest_not_evidence,
        "Optional note" to R.string.shiftinview_optional_note,
        "Share publicly" to R.string.shiftinview_share_publicly,
        "Shared on profile" to R.string.shiftinview_shared_on_profile,
        "Could not share publicly" to R.string.shiftinview_could_not_share_publicly,
        "Community" to R.string.shiftinview_community,
        "Follow reader conversations and public shares without mixing popularity into Signal Score." to R.string.shiftinview_community_detail,
        "Topics gaining attention" to R.string.shiftinview_topics_gaining_attention,
        "Recent public shares" to R.string.shiftinview_recent_public_shares,
        "No community topics yet." to R.string.shiftinview_no_community_topics,
        "Open community" to R.string.shiftinview_open_community,
        "Discussion preview" to R.string.shiftinview_discussion_preview,
        "Reader activity is social context, not evidence quality." to R.string.shiftinview_reader_activity_is_social_context_not_evidence,
        "saves" to R.string.shiftinview_saves,
        "comments" to R.string.shiftinview_comments,
        "Shared publicly by" to R.string.shiftinview_shared_publicly_by,
        "Open discussion" to R.string.shiftinview_open_discussion,
        "Share on my profile" to R.string.shiftinview_share_on_my_profile,
        "Something looks wrong" to R.string.shiftinview_something_looks_wrong,
        "Report an analysis issue" to R.string.shiftinview_report_analysis_issue,
        "Help improve the analysis without voting on which viewpoint you prefer." to R.string.shiftinview_help_improve_the_analysis_without_voting_on,
        "Wrongly grouped stories" to R.string.shiftinview_wrongly_grouped_stories,
        "This is not actually new" to R.string.shiftinview_is_not_actually_new,
        "Source relationship looks wrong" to R.string.shiftinview_source_relationship_looks_wrong,
        "Translation changed the meaning" to R.string.shiftinview_translation_changed_the_meaning,
        "Outdated or superseded information" to R.string.shiftinview_outdated_or_superseded_information,
        "Evidence does not support this assessment" to R.string.shiftinview_evidence_does_not_support_this_assessment,
        "Send analysis feedback" to R.string.shiftinview_send_analysis_feedback,
        "Feedback sent" to R.string.shiftinview_feedback_sent,
        "Could not send feedback" to R.string.shiftinview_could_not_send_feedback,
        "Estimates how many genuinely distinct reporting chains sit behind published coverage." to R.string.shiftinview_estimates_how_many_genuinely_distinct_reporting,
        "Shows evidence dimensions that are still missing, not which viewpoint is politically correct." to R.string.shiftinview_shows_evidence_dimensions_that_are_still_missing,
        "Compares materially new structured information with the amount of coverage." to R.string.shiftinview_compares_materially_new_structured_information,
        "Separates high coverage volume from actual information density." to R.string.shiftinview_separates_high_coverage_volume_from_actual_information,
        "Distinguishes a short attention spike from a signal that persists across time." to R.string.shiftinview_distinguishes_a_short_attention_spike_from_a,
        "Compares what was reasonably expected from earlier evidence with what later happened." to R.string.shiftinview_compares_what_was_reasonably_expected_from_earlier,
        "Tracks which aspect of the same development is being emphasized over time." to R.string.shiftinview_tracks_which_aspect_of_the_same_development,
        "Highlights claims that may now be stale, disputed or superseded." to R.string.shiftinview_highlights_claims_that_may_now_be_stale,
        "Got it" to R.string.shiftinview_got_it,
        "Choose your own collection or one shared with you." to R.string.shiftinview_choose_your_own_collection_or_one_shared,
        "Collection settings" to R.string.shiftinview_collection_settings,
        "Description" to R.string.shiftinview_description,
        "Collection visibility" to R.string.shiftinview_collection_visibility,
        "Add collaborator" to R.string.shiftinview_add_collaborator,
        "Add" to R.string.shiftinview_add,
        "Collaborator added" to R.string.shiftinview_collaborator_added,
        "Could not add collaborator" to R.string.shiftinview_could_not_add_collaborator,
        "Manage collaborators" to R.string.shiftinview_manage_collaborators,
        "Remove collaborator" to R.string.shiftinview_remove_collaborator,
        "Collaborator removed" to R.string.shiftinview_collaborator_removed,
        "Could not remove collaborator" to R.string.shiftinview_could_not_remove_collaborator,
        "Could not save collection settings" to R.string.shiftinview_could_not_save_collection_settings,
        "Save briefing offline" to R.string.shiftinview_save_briefing_offline,
        "Briefing saved offline" to R.string.shiftinview_briefing_saved_offline,
        "Nothing to save yet" to R.string.shiftinview_nothing_to_save_yet,
        "Only ShiftInView-generated briefing text is stored offline; publisher articles are not downloaded." to R.string.shiftinview_only_shiftinview_generated_briefing_text_is_stored,
        "No offline briefs" to R.string.shiftinview_no_offline_briefs,
        "Save a Catch Me Up briefing before you lose connectivity." to R.string.shiftinview_save_a_catch_me_up_briefing_before,
        "Follow" to R.string.shiftinview_follow_2,
        "Mute" to R.string.shiftinview_mute,
        "Share on profile" to R.string.shiftinview_share_on_profile,
        "Reader activity" to R.string.shiftinview_reader_activity,
        "Social popularity never changes evidence or Signal Score." to R.string.shiftinview_social_popularity_never_changes_evidence_or_signal,
        "Public shares" to R.string.shiftinview_public_shares_2,
        "Search people with @handle" to R.string.shiftinview_search_people_with_handle,
    )

    fun isTurkish(context: Context): Boolean {
        val appTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (appTags.isNotBlank()) return appTags.split(',').firstOrNull()?.startsWith("tr", true) == true
        val cfg = context.resources.configuration
        val locale = if (android.os.Build.VERSION.SDK_INT >= 24) cfg.locales[0] else @Suppress("DEPRECATION") cfg.locale
        return locale.language.equals("tr", true)
    }

    fun t(context: Context, english: String): String {
        val id = ids[english]
        if (id == null) return if (isTurkish(context)) dynamicTr(english) else english
        val locale = if (isTurkish(context)) java.util.Locale("tr","TR") else java.util.Locale.ENGLISH
        val cfg = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(cfg).getString(id)
    }

    private fun dynamicTr(v: String): String {
        val exact = when (v) {
            "More details" -> "Daha fazla ayrıntı"
            "Less details" -> "Daha az ayrıntı"
            "Open deep analysis" -> "Derin analizi aç"
            "Hide deep analysis" -> "Derin analizi gizle"
            "1 · App language" -> "1 · Uygulama dili"
            "Signing in…" -> "Giriş yapılıyor…"
            "Creating account…" -> "Hesap oluşturuluyor…"
            "Could not send reset email." -> "Sıfırlama e-postası gönderilemedi."
            "Password reset email sent." -> "Şifre sıfırlama e-postası gönderildi."
            "Search saved. Alerts need a text query and development-level filters; this search remains reusable without alerts." -> "Arama kaydedildi. Uyarılar için metin sorgusu ve gelişme düzeyi filtreler gerekir; bu aramayı uyarı olmadan yeniden kullanabilirsin."
            "Use valid YYYY-MM-DD dates." -> "Geçerli YYYY-AA-GG tarihleri kullan."
            "No reader signals yet." -> "Henüz okuyucu sinyali yok."
            "Report post" -> "Gönderiyi bildir"
            "Report signal" -> "Sinyali bildir"
            "Welcome to ShiftInView" -> "ShiftInView’e hoş geldin"
            "Sign in to keep your profile, research and private library synced across devices." -> "Profilini, araştırmalarını ve özel kütüphaneni cihazlar arasında eşitlemek için giriş yap."
            "Email" -> "E-posta"
            "Password" -> "Şifre"
            "Sign in" -> "Giriş yap"
            "Create account" -> "Hesap oluştur"
            "Forgot password" -> "Şifremi unuttum"
            "Enter your email first." -> "Önce e-posta adresini gir."
            "Use a valid email and a password of at least 6 characters." -> "Geçerli bir e-posta adresi ve en az 6 karakterlik bir şifre kullan."
            "Authentication failed." -> "Kimlik doğrulama başarısız oldu."
            "Reader technology signals" -> "Okuyucu teknoloji sinyalleri"
            "Independent reader signals" -> "Bağımsız okuyucu sinyalleri"
            "Open reader signals" -> "Okuyucu sinyallerini aç"
            "Create or discover structured technology signals with source, time horizon, expected impact and opportunity/risk. Reader popularity never changes evidence quality." -> "Kaynak, zaman ufku, beklenen etki ve fırsat/risk alanlarıyla yapılandırılmış teknoloji sinyalleri oluştur veya keşfet. Okuyucu popülerliği kanıt kalitesini asla değiştirmez."
            "Reader signals" -> "Okuyucu sinyalleri"
            "Create technology signal" -> "Teknoloji sinyali oluştur"
            "Technology signal" -> "Teknoloji sinyali"
            "Publish signal" -> "Sinyali yayımla"
            "All" -> "Tümü"
            "Mine" -> "Benimkiler"
            "Saved" -> "Kaydedilenler"
            "Category / sector" -> "Kategori / sektör"
            "Time horizon" -> "Zaman ufku"
            "Expected impact" -> "Beklenen etki"
            "Opportunity / risk" -> "Fırsat / risk"
            "Source URL" -> "Kaynak URL"
            "Summary" -> "Özet"
            "Title" -> "Başlık"
            "Reader-created signal" -> "Okuyucu tarafından oluşturulan sinyal"
            "Reader-created technology signals are social contributions. They never enter ShiftInView's evidence-based Signal Score." -> "Okuyucuların oluşturduğu teknoloji sinyalleri sosyal katkılardır. ShiftInView’in kanıta dayalı Sinyal Puanına asla dahil olmazlar."
            "Delete signal?" -> "Sinyal silinsin mi?"
            "This removes the signal and its discussion." -> "Bu işlem sinyali ve tartışmasını kaldırır."
            "Delete" -> "Sil"
            "Cancel" -> "İptal"
            "Title and summary are required." -> "Başlık ve özet zorunludur."
            "Use a valid http/https source URL." -> "Geçerli bir http/https kaynak URL’si kullan."
            "Could not save signal" -> "Sinyal kaydedilemedi"
            "Signal not found" -> "Sinyal bulunamadı"
            "Add a comment" -> "Yorum ekle"
            "Could not post comment" -> "Yorum gönderilemedi"
            "Reply" -> "Yanıtla"
            "Edit comment" -> "Yorumu düzenle"
            "Save" -> "Kaydet"
            "Importance 1–5" -> "Önem 1–5"
            "Credibility 1–5" -> "Güvenilirlik 1–5"
            "Rate this reader signal" -> "Bu okuyucu sinyalini değerlendir"
            "Community ratings are social context and never change ShiftInView's evidence-based Signal Score." -> "Topluluk değerlendirmeleri yalnızca sosyal bağlamdır ve ShiftInView’in kanıta dayalı Sinyal Puanını asla değiştirmez."
            "Use ratings from 1 to 5." -> "1 ile 5 arasında puan kullan."
            "Research Rooms" -> "Araştırma Odaları"
            "Research room" -> "Araştırma odası"
            "New research room" -> "Yeni araştırma odası"
            "Room name" -> "Oda adı"
            "Research question" -> "Araştırma sorusu"
            "Description" -> "Açıklama"
            "Create" -> "Oluştur"
            "Delete research room?" -> "Araştırma odası silinsin mi?"
            "This removes the room and its collected evidence." -> "Bu işlem odayı ve toplanan kanıtları kaldırır."
            "Edit research room" -> "Araştırma odasını düzenle"
            "Only the room owner can manage collaborators." -> "Yalnızca oda sahibi ortak çalışanları yönetebilir."
            "Collaborators: @handle or UID, comma-separated" -> "Ortak çalışanlar: @kullanıcıadı veya UID, virgülle ayır"
            "Manage collaborators" -> "Ortak çalışanları yönet"
            "Development ID" -> "Gelişme kimliği"
            "Evidence title" -> "Kanıt başlığı"
            "Research note" -> "Araştırma notu"
            "Add evidence" -> "Kanıt ekle"
            "Add" -> "Ekle"
            "Weekly research summary" -> "Haftalık araştırma özeti"
            "Personal calibration" -> "Kişisel kalibrasyon"
            "Forecast Ledger" -> "Tahmin Defteri"
            "Forecast question" -> "Tahmin sorusu"
            "Probability 1–99" -> "Olasılık 1–99"
            "Rationale" -> "Gerekçe"
            "New forecast" -> "Yeni tahmin"
            "Use a question, probability 1–99 and YYYY-MM-DD date." -> "Bir soru, 1–99 arası olasılık ve YYYY-AA-GG biçiminde tarih kullan."
            "Resolve forecast" -> "Tahmini sonuçlandır"
            "Did the forecasted outcome occur? This locks a personal Brier score for calibration." -> "Tahmin edilen sonuç gerçekleşti mi? Bu işlem kişisel kalibrasyon için Brier puanını kesinleştirir."
            "Occurred" -> "Gerçekleşti"
            "Did not occur" -> "Gerçekleşmedi"
            "No target date" -> "Hedef tarih yok"
            "lower is better" -> "daha düşük daha iyi"
            "Claim–Evidence Map" -> "İddia–Kanıt Haritası"
            "Claim" -> "İddia"
            "Notes" -> "Notlar"
            "Evidence note" -> "Kanıt notu"
            "Supporting" -> "Destekleyen"
            "Challenging" -> "Karşı çıkan"
            "Context" -> "Bağlam"
            "Add to Claim–Evidence Map" -> "İddia–Kanıt Haritasına ekle"
            "Add to Research Room" -> "Araştırma Odasına ekle"
            "Post discussion" -> "Gönderi tartışması"
            "Write a reply… Type @ to mention someone" -> "Yanıt yaz… Birinden bahsetmek için @ kullan"
            "Could not edit comment" -> "Yorum düzenlenemedi"
            "Delete comment" -> "Yorumu sil"
            "Rate post" -> "Gönderiyi değerlendir"
            "Post quality 1–5" -> "Gönderi kalitesi 1–5"
            "Rate this post" -> "Bu gönderiyi değerlendir"
            "This is a social post-quality rating. It never changes Signal Score or evidence quality." -> "Bu sosyal bir gönderi kalitesi değerlendirmesidir. Sinyal Puanını veya kanıt kalitesini asla değiştirmez."
            "Use a rating from 1 to 5." -> "1 ile 5 arasında bir puan kullan."
            "Development context" -> "Gelişme bağlamı"
            "Discuss development" -> "Gelişmeyi tartış"
            "Rate development" -> "Gelişmeyi değerlendir"
            "Open development" -> "Gelişmeyi aç"
            "Open profile" -> "Profili aç"
            "comments" -> "yorum"
            "Any source type" -> "Tüm kaynak türleri"
            "Any community format" -> "Tüm topluluk formatları"
            "Add a query or at least one filter." -> "Bir arama ifadesi veya en az bir filtre ekle."
            "Search ShiftInView" -> "ShiftInView’de ara"
            "Hashtag (optional)" -> "Hashtag (isteğe bağlı)"
            "Sector / category (optional)" -> "Sektör / kategori (isteğe bağlı)"
            "Source (optional)" -> "Kaynak (isteğe bağlı)"
            "Country / region (optional)" -> "Ülke / bölge (isteğe bağlı)"
            "Reader / author handle (optional)" -> "Okuyucu / yazar kullanıcı adı (isteğe bağlı)"
            "From date YYYY-MM-DD" -> "Başlangıç tarihi YYYY-AA-GG"
            "To date YYYY-MM-DD" -> "Bitiş tarihi YYYY-AA-GG"
            "Minimum Signal Score 0–100" -> "Minimum Sinyal Puanı 0–100"
            "Development" -> "Gelişme"
            "Source & time" -> "Kaynak ve zaman"
            "Community" -> "Topluluk"
            "Signal & sorting" -> "Sinyal ve sıralama"
            "Run search" -> "Aramayı çalıştır"
            "View saved searches" -> "Kaydedilmiş aramaları gör"
            "Results" -> "Sonuçlar"
            "Searching…" -> "Aranıyor…"
            "No matching developments found." -> "Eşleşen gelişme bulunamadı."
            "Enter at least two characters, or clear the text query and use filters." -> "En az iki karakter gir veya metin aramasını temizleyip filtreleri kullan."
            "Discard unpublished edits?" -> "Yayımlanmamış değişiklikler bırakılsın mı?"
            "Your published post will stay unchanged." -> "Yayımlanmış gönderin değişmeden kalır."
            "Discard edits" -> "Değişiklikleri bırak"
            "Keep editing" -> "Düzenlemeye devam et"
            "Leave this draft?" -> "Bu taslaktan çıkılsın mı?"
            "Save it for later or discard it before leaving." -> "Çıkmadan önce daha sonrası için kaydet veya taslağı sil."
            "Save draft & leave" -> "Taslağı kaydet ve çık"
            "Discard draft" -> "Taslağı sil"
            "Sign out" -> "Çıkış yap"
            "Signed out" -> "Çıkış yapıldı"
            "2 · What should ShiftInView watch?" -> "2 · ShiftInView neleri takip etsin?"
            "3 · Start your intelligence feed" -> "3 · Akıllı akışını başlat"
            "Active discussions" -> "Aktif tartışmalar"
            "All topics" -> "Tüm konular"
            "Change language" -> "Dili değiştir"
            "Choose 3–5 areas for your starting feed. Following, mute and More/Less controls can refine this later." -> "Başlangıç akışın için 3–5 alan seç. Takip, sessize alma ve Daha Fazla/Daha Az kontrolleriyle bunu sonra geliştirebilirsin."
            "Choose a recent development" -> "Yakın tarihli bir gelişme seç"
            "Choose your interface language and the areas you want ShiftInView to watch first. Both can be changed later." -> "Arayüz dilini ve ShiftInView’in önce takip etmesini istediğin alanları seç. İkisini de daha sonra değiştirebilirsin."
            "Community assessment" -> "Topluluk değerlendirmesi"
            "Community assessment is a reader opinion layer. It does not affect Signal Score." -> "Topluluk değerlendirmesi okuyucu görüşü katmanıdır. Sinyal Puanını etkilemez."
            "Community ≠ Signal" -> "Topluluk ≠ Sinyal"
            "Could not remove share" -> "Paylaşım kaldırılamadı"
            "Could not update reaction" -> "Tepki güncellenemedi"
            "Create with context" -> "Bağlamla oluştur"
            "Credibility" -> "Güvenilirlik"
            "Daily & weekly shifts" -> "Günlük ve haftalık özetler"
            "Delivery" -> "Teslim"
            "Developments connected to the topics, entities and readers you follow." -> "Takip ettiğin konular, varlıklar ve okuyucularla bağlantılı gelişmeler."
            "Discuss" -> "Tartış"
            "Dynamic color" -> "Dinamik renk"
            "Edit share" -> "Paylaşımı düzenle"
            "Editorial visual for this development" -> "Bu gelişme için editoryal görsel"
            "Explore by signal space" -> "Sinyal alanına göre keşfet"
            "Find people" -> "Kişi bul"
            "Foresight" -> "Öngörü"
            "Importance" -> "Önem"
            "Interface language only. Source articles remain in the publisher’s original language unless you explicitly request a translation." -> "Yalnızca arayüz dili. Açıkça çeviri istemediğin sürece kaynak makaleler yayıncının özgün dilinde kalır."
            "Language & translation" -> "Dil ve çeviri"
            "Live & upcoming" -> "Canlı ve yaklaşan"
            "Loading reader activity…" -> "Okuyucu etkinliği yükleniyor…"
            "No strongly related development is available yet." -> "Henüz güçlü biçimde ilişkili bir gelişme yok."
            "On Android 12+, ShiftInView can use your device accent palette while keeping evidence labels semantically consistent." -> "Android 12 ve üzerinde ShiftInView, kanıt etiketlerinin anlamını korurken cihazının vurgu renklerini kullanabilir."
            "Open brief" -> "Özeti aç"
            "Organize & watch" -> "Düzenle ve izle"
            "PREVIEW" -> "ÖNİZLEME"
            "Public share saved" -> "Herkese açık paylaşım kaydedildi"
            "Rate importance & credibility" -> "Önem ve güvenilirliği değerlendir"
            "Reader" -> "Okuyucu"
            "Reader reactions and assessments are social context only; they never change Signal Score." -> "Okuyucu tepkileri ve değerlendirmeleri yalnızca sosyal bağlamdır; Sinyal Puanını asla değiştirmez."
            "Readers" -> "Okuyucular"
            "Recent shifts" -> "Son özetler"
            "Related developments" -> "İlgili gelişmeler"
            "Remove from profile" -> "Profilden kaldır"
            "Save public share" -> "Herkese açık paylaşımı kaydet"
            "Signal spaces" -> "Sinyal alanları"
            "Start ShiftInView" -> "ShiftInView’i başlat"
            "TODAY’S BRIEF" -> "BUGÜNÜN ÖZETİ"
            "Use the Android system palette" -> "Android sistem renk paletini kullan"
            "Useful" -> "Faydalı"
            "View saved as" -> "Kaydedilenleri şöyle göster"
            "assessments" -> "değerlendirme"
            "credibility" -> "güvenilirlik"
            "importance" -> "önem"
            "items" -> "öğe"
            "useful" -> "faydalı"
            "‹ Back" -> "‹ Geri"
            "Notable signal" -> "Dikkate değer sinyal"
            "Watch" -> "İzle"
            "Time-sensitive" -> "Zamana duyarlı"
            "Updated" -> "Güncellendi"
            "High materiality" -> "Yüksek önem derecesi"
            "Primary source missing" -> "Birincil kaynak eksik"
            "Independent confirmation" -> "Bağımsız doğrulama"
            "Multi-source" -> "Çok kaynaklı"
            "Developing" -> "Gelişiyor"
            "Broad agreement" -> "Geniş görüş birliği"
            "Mixed evidence" -> "Karışık kanıt"
            "Needs review" -> "İnceleme gerekli"
            "Preview" -> "Önizleme"
            "Now" -> "Şimdi"
            "Recent" -> "Yeni"
            "Rising" -> "Yükselişte"
            "No public shares yet" -> "Henüz herkese açık paylaşım yok"
            "Update the areas you follow and the interface language." -> "Takip ettiğin alanları ve arayüz dilini güncelle."
            "No shifts yet" -> "Henüz özet yok"
            "Useful ✓" -> "Faydalı ✓"
            "Assessment saved" -> "Değerlendirme kaydedildi"
            "Technology reader" -> "Teknoloji okuyucusu"
            "Complete setup to open your feed." -> "Akışını açmak için kurulumu tamamla."
            "share" -> "paylaşım"
            "topic" -> "konu"
            "No recent developments" -> "Yakın tarihli gelişme yok"
            "Open a development first, then come back here to discuss or share it." -> "Önce bir gelişme aç, ardından tartışmak veya paylaşmak için buraya dön."
            "New collection" -> "Yeni koleksiyon"
            "Private, public or shared knowledge sets." -> "Özel, herkese açık veya paylaşılan bilgi kümeleri."
            "Create watchlist" -> "İzleme listesi oluştur"
            "Keep a focused feed around selected topics and entities." -> "Seçili konu ve varlıklar etrafında odaklı bir akış tut."
            "Ask a watch question" -> "İzleme sorusu sor"
            "Track evidence that supports, challenges or adds context to a question." -> "Bir soruyu destekleyen, zorlayan veya bağlam ekleyen kanıtları izle."
            "Open saved" -> "Kaydedilenleri aç"
            "Return to your private Library, notes and saved view modes." -> "Özel Kütüphanene, notlarına ve kayıt görünüm seçeneklerine dön."
            else -> null
        }
        if (exact != null) return exact

        return when {
            Regex("^([0-9]+) sources?$").matches(v) -> v.replace("sources", "kaynak").replace("source", "kaynak")
            v.startsWith("Time zone: ") -> v.replace("Time zone: ", "Saat dilimi: ")
            v.startsWith("Topic: ") -> v.replace("Topic: ", "Konu: ")
            v.startsWith("Entity: ") -> v.replace("Entity: ", "Varlık: ")
            v.startsWith("Hide ") -> "Gizle: " + v.removePrefix("Hide ")
            v.startsWith("Evidence: ") -> v.replace("Evidence: ", "Kanıt: ").replace("source item(s)", "kaynak öğesi").replace("confidence", "güven")
            v.contains(" source(s)") -> v.replace(" source(s)", " kaynak")
            v.contains(" source") -> v.replace(" sources", " kaynak").replace(" source", " kaynak")
            else -> v
        }
    }

    fun eventType(context: Context, raw: String): String {
        if (!isTurkish(context)) return raw
        return when (raw.trim().lowercase()) {
            "development" -> "Gelişme"
            "product launch" -> "Ürün lansmanı"
            "research" -> "Araştırma"
            "funding" -> "Yatırım"
            "acquisition" -> "Satın alma"
            "regulation" -> "Düzenleme"
            "security incident" -> "Güvenlik olayı"
            "partnership" -> "Ortaklık"
            "benchmark" -> "Karşılaştırma testi"
            "leadership change" -> "Yönetim değişikliği"
            else -> raw
        }
    }

    fun status(context: Context, raw: String): String {
        val normalized = raw.trim().lowercase()
        if (!isTurkish(context)) {
            return when (normalized) {
                "attention_heavy_low_yield" -> "Attention-heavy, low yield"
                "potentially_undercovered_high_signal" -> "Potentially undercovered, high signal"
                "technical_progress" -> "Technical progress"
                "scaling_constraints" -> "Scaling constraints"
                "risk_safety" -> "Risk & safety"
                "regulation_policy" -> "Regulation & policy"
                "competition_strategy" -> "Competition & strategy"
                "primary_source_gap" -> "Primary source gap"
                "independence_gap" -> "Independence gap"
                "attribution_gap" -> "Attribution gap"
                "counterevidence_gap" -> "Counterevidence gap"
                "technical_evidence_gap" -> "Technical evidence gap"
                "geographic_gap" -> "Geographic gap"
                "framing_concentration" -> "Framing concentration"
                "coverage_gap" -> "Coverage gap"
                "certainty_strengthened" -> "Certainty strengthened"
                "certainty_weakened" -> "Certainty weakened"
                "numeric_changed" -> "Number changed"
                "date_changed" -> "Date changed"
                "wording_drift" -> "Wording changed"
                "polarity_changed" -> "Position reversed"
                else -> raw.replace('_', ' ')
            }
        }
        return when (normalized) {
            "steady" -> "Dengeli"
            "flash" -> "Ani"
            "emerging" -> "Yükselen"
            "structural" -> "Yapısal"
            "fading" -> "Zayıflayan"
            "current" -> "Güncel"
            "aging" -> "Yaşlanan"
            "superseded" -> "Yerine yenisi geçmiş"
            "disputed" -> "Tartışmalı"
            "stale" -> "Eski"
            "open" -> "Açık"
            "resolved" -> "Çözüldü"
            "mixed" -> "Karışık"
            "partial agreement" -> "Kısmi görüş birliği"
            "broad agreement" -> "Geniş görüş birliği"
            "insufficient data", "insufficient_data" -> "Yetersiz veri"
            "high" -> "Yüksek"
            "medium" -> "Orta"
            "low" -> "Düşük"
            "observed" -> "Gözlendi"
            "delayed" -> "Gecikti"
            "early" -> "Erken"
            "matched" -> "Beklentiyle uyumlu"
            "attention_heavy_low_yield" -> "Yüksek ilgi, düşük bilgi getirisi"
            "potentially_undercovered_high_signal" -> "Düşük kapsamlı olası yüksek sinyal"
            "technical_progress" -> "Teknik ilerleme"
            "commercialization" -> "Ticarileşme"
            "scaling_constraints" -> "Ölçekleme kısıtları"
            "risk_safety" -> "Risk ve güvenlik"
            "regulation_policy" -> "Düzenleme ve politika"
            "competition_strategy" -> "Rekabet ve strateji"
            "primary_source_gap" -> "Birincil kaynak eksiği"
            "independence_gap" -> "Bağımsız doğrulama eksiği"
            "attribution_gap" -> "Atıf eksiği"
            "counterevidence_gap" -> "Karşı kanıt eksiği"
            "technical_evidence_gap" -> "Teknik kanıt eksiği"
            "geographic_gap" -> "Coğrafi kapsam eksiği"
            "framing_concentration" -> "Çerçeve yoğunlaşması"
            "coverage_gap" -> "Kapsam eksiği"
            "certainty_strengthened" -> "Kesinlik güçlendi"
            "certainty_weakened" -> "Kesinlik zayıfladı"
            "numeric_changed" -> "Sayı değişti"
            "date_changed" -> "Tarih değişti"
            "wording_drift" -> "İfade değişti"
            "polarity_changed" -> "Tutum tersine döndü"
            else -> raw.replace('_', ' ')
        }
    }

    fun localizeTree(view: View) {
        val c = view.context
        if (view is TextView) {
            val raw = view.text?.toString().orEmpty()
            if (raw.isNotBlank()) view.text = t(c, raw)
            val hint = view.hint?.toString().orEmpty()
            if (hint.isNotBlank()) view.hint = t(c, hint)
            val desc = view.contentDescription?.toString().orEmpty()
            if (desc.isNotBlank()) view.contentDescription = t(c, desc)
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) localizeTree(view.getChildAt(i))
    }
    }
