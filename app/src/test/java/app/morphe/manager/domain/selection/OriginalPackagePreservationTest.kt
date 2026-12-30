/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-manager
 */

package app.morphe.manager.domain.selection

import app.morphe.manager.domain.selection.PatchSelectionUtils.resetOptionsForPatch
import app.morphe.manager.domain.selection.PatchSelectionUtils.updateOption
import app.morphe.manager.patcher.patch.Option
import app.morphe.manager.patcher.patch.PatchBundleInfo
import app.morphe.manager.patcher.patch.PatchInfo
import app.morphe.manager.util.KnownApps
import app.morphe.manager.util.Options
import app.morphe.manager.util.PatchSelection
import kotlinx.collections.immutable.toImmutableList
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val BUNDLE = 0
private const val CLONE_PATCH = "Clone app"
private const val MICROG_PATCH = "MicroG support"
private const val BRANDING_PATCH = "Custom branding"
private const val BRANDING_OPTION = "customName"

class OriginalPackagePreservationTest {
    private fun clonePatch() = PatchInfo(
        name = CLONE_PATCH,
        description = null,
        include = false,
        compatiblePackages = null,
        options = listOf(
            Option(
                title = PACKAGE_NAME_OPTION_KEY,
                key = PACKAGE_NAME_OPTION_KEY,
                description = "",
                required = true,
                type = typeOf<String>(),
                default = "Default",
                presets = null,
                validator = { true }
            )
        ).toImmutableList()
    )

    private fun patch(name: String, include: Boolean = true) = PatchInfo(
        name = name,
        description = null,
        include = include,
        compatiblePackages = null,
        options = null
    )

    private fun youtubeMusicBundle(
        uid: Int = BUNDLE,
        compatible: List<PatchInfo> = listOf(patch(MICROG_PATCH), patch(BRANDING_PATCH))
    ): PatchBundleInfo.Scoped {
        val universal = listOf(clonePatch())
        return PatchBundleInfo.Scoped(
            name = "Morphe",
            version = null,
            uid = uid,
            enabled = true,
            patches = compatible + universal,
            compatible = compatible,
            incompatible = emptyList(),
            universal = universal
        )
    }

    @Test
    fun `YouTube Music defaults select the clone patch so its package option reaches the patcher`() {
        val bundle = youtubeMusicBundle()
        val defaults: PatchSelection = mapOf(BUNDLE to setOf(MICROG_PATCH, BRANDING_PATCH))

        val result = defaults.withDefaultOriginalPackage(
            originalPackageName = KnownApps.YOUTUBE_MUSIC,
            bundles = listOf(bundle),
            allowIncompatible = false
        )

        assertEquals(setOf(CLONE_PATCH, MICROG_PATCH, BRANDING_PATCH), result[BUNDLE])
    }

    @Test
    fun `other apps keep their default selection unchanged`() {
        val bundle = youtubeMusicBundle()
        val defaults: PatchSelection = mapOf(BUNDLE to setOf(MICROG_PATCH))

        val result = defaults.withDefaultOriginalPackage(
            originalPackageName = KnownApps.YOUTUBE,
            bundles = listOf(bundle),
            allowIncompatible = false
        )

        assertEquals(defaults, result)
    }

    @Test
    fun `nothing selected adds no package-name patch`() {
        val bundle = youtubeMusicBundle()

        val result = emptyMap<Int, Set<String>>().withDefaultOriginalPackage(
            originalPackageName = KnownApps.YOUTUBE_MUSIC,
            bundles = listOf(bundle),
            allowIncompatible = false
        )

        assertEquals(emptyMap(), result)
    }

    @Test
    fun `YouTube Music defaults give the selected clone patch the official package`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))

        val result = emptyMap<Int, Map<String, Map<String, Any?>>>()
            .withDefaultOriginalPackageOption(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                selection = selection,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )

        assertEquals(KnownApps.YOUTUBE_MUSIC, result[BUNDLE]?.get(CLONE_PATCH)?.get(PACKAGE_NAME_OPTION_KEY))
    }

    @Test
    fun `YouTube Music defaults keep branding options when adding the package`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, BRANDING_PATCH))
        val existing: Options = mapOf(
            BUNDLE to mapOf(
                BRANDING_PATCH to mapOf(BRANDING_OPTION to "My Music")
            )
        )

        val result = existing.withDefaultOriginalPackageOption(
            originalPackageName = KnownApps.YOUTUBE_MUSIC,
            selection = selection,
            declaresPackageName = listOf(bundle)::patchDeclaresPackageName
        )

        assertEquals("My Music", result[BUNDLE]?.get(BRANDING_PATCH)?.get(BRANDING_OPTION))
        assertEquals(KnownApps.YOUTUBE_MUSIC, result[BUNDLE]?.get(CLONE_PATCH)?.get(PACKAGE_NAME_OPTION_KEY))
    }

    @Test
    fun `an explicit package override is preserved`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val existing: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to "app.morphe.android.youtube.music")
            )
        )

        val result = existing.withDefaultOriginalPackageOption(
            originalPackageName = KnownApps.YOUTUBE_MUSIC,
            selection = selection,
            declaresPackageName = listOf(bundle)::patchDeclaresPackageName
        )

        assertEquals(
            "app.morphe.android.youtube.music",
            result[BUNDLE]?.get(CLONE_PATCH)?.get(PACKAGE_NAME_OPTION_KEY)
        )
    }

    @Test
    fun `an explicit clear is preserved`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val existing: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to "")
            )
        )

        val result = existing.withDefaultOriginalPackageOption(
            originalPackageName = KnownApps.YOUTUBE_MUSIC,
            selection = selection,
            declaresPackageName = listOf(bundle)::patchDeclaresPackageName
        )

        assertTrue(result[BUNDLE]?.get(CLONE_PATCH)?.containsKey(PACKAGE_NAME_OPTION_KEY) == true)
        assertEquals("", result[BUNDLE]?.get(CLONE_PATCH)?.get(PACKAGE_NAME_OPTION_KEY))
    }

    @Test
    fun `resetting options gives YouTube Music the official package again`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val existing: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to "com.example.clone")
            )
        )

        val result = existing.resetOptionsForPatch(BUNDLE, CLONE_PATCH)
            .withDefaultOriginalPackageOption(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                selection = selection,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )

        assertEquals(KnownApps.YOUTUBE_MUSIC, result[BUNDLE]?.get(CLONE_PATCH)?.get(PACKAGE_NAME_OPTION_KEY))
    }

    @Test
    fun `options for an unselected clone patch are left alone`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(MICROG_PATCH))

        val result = emptyMap<Int, Map<String, Map<String, Any?>>>()
            .withDefaultOriginalPackageOption(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                selection = selection,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )

        assertEquals(emptyMap(), result)
    }

    @Test
    fun `other apps keep their options unchanged`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val existing: Options = emptyMap()

        val result = existing.withDefaultOriginalPackageOption(
            originalPackageName = KnownApps.YOUTUBE,
            selection = selection,
            declaresPackageName = listOf(bundle)::patchDeclaresPackageName
        )

        assertEquals(existing, result)
    }

    @Test
    fun `a YouTube Music clone patch keeping the official package does not count as a rename`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val options: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to KnownApps.YOUTUBE_MUSIC)
            )
        )

        assertFalse(
            selection.selectsRename(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                options = options,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )
        )
    }

    @Test
    fun `a YouTube Music clone patch with another package counts as a rename`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val options: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to "app.morphe.android.youtube.music")
            )
        )

        assertTrue(
            selection.selectsRename(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                options = options,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )
        )
    }

    @Test
    fun `a YouTube Music clone patch cleared to the bundle default counts as a rename`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val options: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to "")
            )
        )

        assertTrue(
            selection.selectsRename(
                originalPackageName = KnownApps.YOUTUBE_MUSIC,
                options = options,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )
        )
    }

    @Test
    fun `other apps keep the existing rename rule whatever their option says`() {
        val bundle = youtubeMusicBundle()
        val selection: PatchSelection = mapOf(BUNDLE to setOf(CLONE_PATCH, MICROG_PATCH))
        val options: Options = mapOf(
            BUNDLE to mapOf(
                CLONE_PATCH to mapOf(PACKAGE_NAME_OPTION_KEY to KnownApps.YOUTUBE)
            )
        )

        assertTrue(
            selection.selectsRename(
                originalPackageName = KnownApps.YOUTUBE,
                options = options,
                declaresPackageName = listOf(bundle)::patchDeclaresPackageName
            )
        )
    }
}
