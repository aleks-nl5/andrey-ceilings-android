package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.navigation.AppNavigationState

/**
 * Host exit policy reads the actual editor state synchronously, without copying
 * a saving flag through effects or into ID-only navigation snapshots.
 * Hosts bind their current editor and pass every navigation change through transition().
 */
class MeasurementCreateNavigationGuard {
    val quoteSession = MeasurementQuoteSession()
    private var quoteStore: MeasurementElementsStore? = null
    fun bindQuotes(store: MeasurementElementsStore?) { quoteStore = store }
    private val quoteSaving: Boolean get() = quoteSession.saving || quoteStore?.savingQuote == true
    var requestedAreaPlacement: Pair<String,String>? = null
    var requestedLinePlacement: Pair<String,String>? = null
    val fullscreen = kotlinx.coroutines.flow.MutableStateFlow(false)
    private var edit: MeasurementEditModel? = null
    private var quoteExit: ((() -> Unit) -> Boolean)? = null
    private var surfaceBack: (() -> Boolean)? = null
    private var surfaceCanPreview: (() -> Boolean)? = null
    fun bindEdit(model: MeasurementEditModel) { edit = model }
    fun unbindEdit(model: MeasurementEditModel) {
        if (edit === model && !model.state.value.saving && !model.state.value.checking && !model.state.value.saved && !model.state.value.exitReady) edit = null
    }
    fun bindSurface(back: () -> Boolean) = bindSurface(back, null)
    fun bindSurface(back: () -> Boolean, canPreview: (() -> Boolean)?) {
        surfaceBack = back
        surfaceCanPreview = canPreview
    }
    fun unbindSurface(back: () -> Boolean) {
        if (surfaceBack === back) {
            surfaceBack = null
            surfaceCanPreview = null
        }
    }

    /** Read-only predictive Back eligibility. Never invoke surfaceBack/requestExit to inspect a gesture. */
    fun canPreviewExistingEditorBack(current: AppNavigationState): Boolean {
        val route = current.measurementEdit ?: return false
        val state = edit?.state?.value ?: return false
        return route.projectId == state.draft.projectId &&
            route.measurementId == state.original.measurementId &&
            !quoteSaving && !fullscreen.value && !state.creating &&
            !state.dirty && !state.uncertain && !state.conflict &&
            !state.saving && !state.checking && !state.saved && !state.exitReady &&
            !state.exitRequested && state.drag == null && state.lineDrag == null &&
            state.area.drag == null && surfaceCanPreview?.invoke() == true
    }
    internal fun bindQuoteExit(handler: (() -> Unit) -> Boolean) { quoteExit = handler }
    internal fun unbindQuoteExit(handler: (() -> Unit) -> Boolean) {
        if (quoteExit === handler) quoteExit = null
    }

    private fun requestEditExit(canRequest: () -> Boolean = { true }, close: () -> Unit) {
        val model = edit
        val finish = {
            if (canRequest()) {
                if (model == null) close() else model.requestExit(close)
            }
        }
        if (quoteExit?.invoke(finish) != true) finish()
    }

    fun requestClose(close: () -> Unit) {
        if (quoteSaving) return
        if (edit != null) requestEditExit(close = close)
        else close()
    }

    fun blocksExit(current: AppNavigationState): Boolean {
        if (quoteSaving) return true
        val editState = edit?.state?.value
        if (editState != null && (current.measurementEdit?.measurementId == editState.original.measurementId && current.measurementEdit.projectId == editState.draft.projectId ||
            current.measurementDetails?.measurementId == editState.original.measurementId && current.measurementDetails.projectId == editState.draft.projectId)) return editState.saving || editState.checking || editState.saved || editState.exitReady
        if (editState != null && current.measurementCreate?.projectId == editState.draft.projectId)
            return editState.saving || editState.checking || editState.saved || editState.exitReady
        return false
    }

    /**
     * A successful edit is an authorized result, NOT a Back transition. If hosts
     * pass the resulting route through transition() a second time, fullscreen
     * consumes it as Back and strands the saved editor in a disabled state.
     */
    fun deliverEditResult(current: AppNavigationState, projectId: Long, measurementId: Long,
        applyApproved: (AppNavigationState) -> Unit): Boolean {
        val state = edit?.state?.value ?: return false
        if (!state.saved || state.original.measurementId != measurementId || state.draft.projectId != projectId ||
            current.measurementEdit?.measurementId != measurementId || current.measurementEdit.projectId != projectId) return false
        applyApproved(approved(current.measurementSaved(projectId, measurementId)))
        return true
    }

    private fun approved(proposed: AppNavigationState): AppNavigationState {
        if (proposed.measurementEdit == null || edit?.state?.value?.creating == true && proposed.measurementCreate == null) edit = null
        if (proposed.measurementDetails == null && proposed.measurementEdit == null && proposed.measurementCreate == null) fullscreen.value = false
        return proposed
    }

    fun transition(current: AppNavigationState, proposed: AppNavigationState,
        applyApproved: (AppNavigationState) -> Unit = {}): AppNavigationState =
        transition(current, proposed, canApproveDeferred = null, applyApproved = applyApproved)

    /** Check the host origin before a deferred approval can touch the guard or request editor exit. */
    fun transition(current: AppNavigationState, proposed: AppNavigationState,
        canApproveDeferred: (() -> Boolean)?,
        applyApproved: (AppNavigationState) -> Unit): AppNavigationState {
        if (proposed == current || quoteSaving) return current
        val editModel = edit
        val editState = editModel?.state?.value
        if (editState != null && (current.measurementEdit?.measurementId == editState.original.measurementId && current.measurementEdit.projectId == editState.draft.projectId ||
            current.measurementDetails?.measurementId == editState.original.measurementId && current.measurementDetails.projectId == editState.draft.projectId)) {
            if (editState.saving || editState.checking || editState.saved || editState.exitReady) return current
        }
        // Accepted writes / confirmed exit delivery must not be mutated by another Back.
        editModel?.cancelPointDrag(); editModel?.cancelLineDrag(); editModel?.cancelAreaDrag()
        if(proposed==current.back() && editState?.let {!it.dirty && (it.drag!=null || it.lineDrag!=null || it.area.drag!=null)}==true)return current
        if (!blocksExit(current)) {
            if (proposed == current.back() && surfaceBack?.invoke() == true) return current
            if (editState != null && (quoteExit != null || editState.dirty || editState.uncertain)) {
                var next = current
                var synchronous = true
                val originStillOwnsExit = {
                    synchronous || canApproveDeferred == null || canApproveDeferred() && edit === editModel
                }
                requestEditExit(canRequest = originStillOwnsExit) {
                    if (originStillOwnsExit()) {
                        val destination = approved(proposed)
                        if (synchronous) next = destination else applyApproved(destination)
                    }
                }
                synchronous = false
                return next
            }
            return approved(proposed)
        }
        if (editState != null && current.measurementCreate?.projectId == editState.draft.projectId) {
            val completed = editState.createdId?.let { current.measurementCreatedInEditor(editState.draft.projectId, it) }
            return if (completed != null && proposed == completed) approved(proposed) else current
        }
        return current
    }
}
