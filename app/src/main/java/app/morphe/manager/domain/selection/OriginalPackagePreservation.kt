/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-manager
 */

package app.morphe.manager.domain.selection

import app.morphe.manager.domain.selection.PatchSelectionUtils.updateOption
import app.morphe.manager.patcher.patch.PatchBundleInfo
import app.morphe.manager.util.KnownApps
import app.morphe.manager.util.Options
import app.morphe.manager.util.PatchSelection

/** Whether patching this app should keep its own package name unless the user overrides it. */
private fun preservesOriginalPackage(originalPackageName: String) =
    originalPackageName == KnownApps.YOUTUBE_MUSIC

/**
 * Selects the package-name patch of each bundle that already contributes patches, so its
 * package-name option survives the patcher's option filtering. Only YouTube Music needs this
 * by default: its dependency on the rename patch otherwise builds a clone under `*.morphe`.
 */
internal fun PatchSelection.withDefaultOriginalPackage(
    originalPackageName: String,
    bundles: List<PatchBundleInfo.Scoped>,
    allowIncompatible: Boolean
): PatchSelection {
    if (!preservesOriginalPackage(originalPackageName)) return this

    val bundlesByUid = bundles.associateBy { it.uid }
    return mapValues { (bundleUid, selected) ->
        if (selected.isEmpty()) return@mapValues selected

        val bundle = bundlesByUid[bundleUid] ?: return@mapValues selected
        val packageNamePatches = bundle.patchSequence(allowIncompatible)
            .filter { it.declaresPackageName }
            .mapTo(mutableSetOf()) { it.name }
        if (packageNamePatches.isEmpty()) selected else selected + packageNamePatches
    }
}

/**
 * Fills in the original package name for selected patches that declare one when the user has not
 * set that option. A key that is present is an explicit choice, including an explicit clear
 * (`""`), and is left untouched.
 */
internal fun Options.withDefaultOriginalPackageOption(
    originalPackageName: String,
    selection: PatchSelection,
    declaresPackageName: (bundleUid: Int, patchName: String) -> Boolean
): Options {
    if (!preservesOriginalPackage(originalPackageName)) return this

    var result = this
    for ((bundleUid, patchNames) in selection) {
        for (patchName in patchNames) {
            if (!declaresPackageName(bundleUid, patchName)) continue

            val values = result[bundleUid]?.get(patchName)
            if (values == null || PACKAGE_NAME_OPTION_KEY !in values) {
                result = result.updateOption(
                    bundleUid = bundleUid,
                    patchName = patchName,
                    optionKey = PACKAGE_NAME_OPTION_KEY,
                    value = originalPackageName
                )
            }
        }
    }
    return result
}
