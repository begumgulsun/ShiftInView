package com.shiftinview.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider

class ShiftInViewFollowingFeedActivity : AppCompatActivity() {
    private lateinit var viewModel: ShiftInViewFeedViewModel
    private lateinit var screen: ShiftInViewFeedScreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[ShiftInViewFeedViewModel::class.java]
        screen = ShiftInViewFeedScreen(
            activity = this,
            title = ShiftInViewI18n.t(this, "Following"),
            subtitle = ShiftInViewI18n.t(this, "Developments connected to the topics, entities, sources and readers you follow."),
            onOpen = { row -> startActivity(android.content.Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", row.cluster.id)) },
            onMore = { row -> row.canonical?.let { ShiftInViewPersonalizationActionRepository.recordFeedback(it, "more") { viewModel.refresh() } } },
            onLess = { row -> row.canonical?.let { ShiftInViewPersonalizationActionRepository.recordFeedback(it, "less") { viewModel.refresh() } } },
            onRetry = viewModel::retry,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            showBack = true,
        )
        finishShiftScreen(screen.root)
        viewModel.state.observe(this) { screen.render(it) }
        viewModel.loadFollowing()
    }
}
