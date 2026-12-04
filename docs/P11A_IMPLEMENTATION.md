# P11A — реалізація та перевірки

## A1 — інвентар викликів

Пошук за іменами у всіх відстежуваних source sets Android, shared, desktop та
iOS на початковому `3f6a3185` знайшов лише визначення `ObjectsScreen`,
`EstimatePreviewDialog`, `MeasurementDrawingPreview`, `SaveEstimateDialog`
і `SectionTitle`. Це Kotlin-функції з видимістю `internal`. У Swift, XML,
platform adapters та тестах посилань на них немає.

`writeEstimatePdf` має п’ять викликів у трьох інструментальних тестах:
`ImmutableEstimatePdfSnapshotTest`, `EstimateRevisionPortableRestoreTest`
та `MeasuredSidesV3EstimateRegressionTest`. Рендерер переміщено до
`androidTest` зі збереженням викликів і тіла. Поточні preview, export та
print використовують окремий рендерер у `EstimateDocumentExport.kt`.
