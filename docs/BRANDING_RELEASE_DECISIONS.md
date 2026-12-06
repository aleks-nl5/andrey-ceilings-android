# Libellaro — final branding and identity decisions

06.12.2026. **9/9 decisions approved**, #171 remains open; implementation separate authorization. Earlier prohibition on repo/Application ID/namespace changes is superseded by decisions 5–6; existing delivered backup, libellaro.db and PDF mark must not be reimplemented unnecessarily. Verify current assets and name availability before publication.

1. Targeted identity: logo/Android adaptive launcher and monochrome themed icon, startup, About and release materials. Preserve current UI/palettes rather than broad redesign.
2. Standard Android SplashScreen, logo, light/dark backgrounds and smooth handoff. No artificial delay or heavy animation.
3. New Libellaro palette default for new users; retain existing palettes, dynamic system colors and existing user's selection, both themes.
4. **Preserve current PDF Libellaro logo AND text exactly as now**, enabled by default; allow disabling whole mark in PDF settings. Maker/company logo and details remain primary. No mandatory watermark or redesign, preserve existing PDF options, frozen financial/document contracts.
5. Comprehensive transition to Application ID com.libellaro.app before Firebase and publication, align FileProvider, permissions, integrations, CI, signed artifacts and docs. Android treats changed ID as separate app; plan protected backup/restore transfer and verify compatibility, no automatic destructive migration.
6. Targeted rename repository to libellaro, code namespaces to com.libellaro, active module/component/artifact names as appropriate. Preserve Git history and technical identifiers where renaming risks DB, crypto or backup compatibility. Audit affected paths, signing and references first.
7. Internal 0.x.x; closed Firebase testing 1.0.0-beta.1 onward, RC 1.0.0-rc.1 onward, first stable 1.0.0; Semantic Versioning thereafter and strictly increasing Android versionCode across channels.
8. Preserve full development history in GitHub; public in-app history begins at 1.0.0, localized user-facing changes thereafter.
9. One distinct Draft PR before Firebase, integrate identity/palette/rename, localization, CI and documentation; verify signing and backup/restore, phone/tablet physical acceptance. Rename repository after successful integration; no rename or publication at planning time.

Reconcile name availability, package/signature continuity, source vs release artifacts, restore and store policies at execution. Do not treat this planning decision as verified package ownership or legal clearance.
