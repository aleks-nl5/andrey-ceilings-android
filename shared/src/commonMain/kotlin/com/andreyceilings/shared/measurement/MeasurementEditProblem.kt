package com.andreyceilings.shared.measurement

import androidx.compose.runtime.Composable
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class MeasurementEditProblem(internal val diagnosticText: String, internal val label: StringResource) {
    CONFLICT("Замір змінено іншим редактором, видалено або об'єкт недоступний. Перезавантажте запис; чернетку не записано.", Res.string.measurement_problem_conflict),
    REJECTED("Зміни не записано. Перевірте контур, стінні опори й відступи та повторіть збереження. Чернетку залишено для редагування.", Res.string.measurement_problem_rejected),
    RELOAD_UNAVAILABLE("Запис недоступний. Чернетку залишено на екрані.", Res.string.measurement_problem_reload_unavailable),
    INVALID_FOR_SAVE("Перевірте контур, стінні опори й відступи. Чернетку збережено; недопустимі дані не записано.", Res.string.measurement_problem_invalid_for_save),
    SAVE_UNCERTAIN("Результат збереження не підтверджено. Повторіть ту саму спробу або перезавантажте запис; чернетку збережено.", Res.string.measurement_problem_save_uncertain),
    PLACEMENTS_CHANGED("Позначки змінено іншим редактором. Чернетку збережено; перезавантажте актуальні дані.", Res.string.measurement_problem_placements_changed),
    POINT_OUTSIDE("Позначка має бути строго всередині контуру. Чернетка положення не змінена.", Res.string.measurement_problem_point_outside),
    ANCHORS_REQUIRED("Це лише попередня позиція. Задайте коректні виміряні відступи, щоб уточнити нерозв'язану позначку й зберегти всю чернетку.", Res.string.measurement_problem_anchors_required),
    VERTEX_INVALID("Виміряна вершина утворює недопустиму фігуру. Увесь контур фігури має бути всередині стелі без самоперетинів.", Res.string.measurement_problem_vertex_invalid),
    POINT_TAP_OUTSIDE("Торкніться всередині контуру. Точки на стіні та зовні не зберігаються.", Res.string.measurement_problem_point_tap_outside),
    POINT_RETRY_CONFLICT("Ця спроба вже має інші дані або позначку видалено. Перевірте креслення.", Res.string.measurement_problem_point_retry_conflict),
    LINE_UNSUPPORTED("Для лінії потрібна каталогова позиція LINE, м.п., ручна або введена довжина.", Res.string.measurement_problem_line_unsupported),
    LINE_INVALID("Ненульова лінія має повністю лежати всередині контуру, без дотику до стін.", Res.string.measurement_problem_line_invalid),
    LINE_CAPACITY("Довжина ліній разом із зарезервованими перевищує заявлену. Явно виправте кількість.", Res.string.measurement_problem_line_capacity),
    LINE_ANCHORS("Для уточнення задайте виміряні опори обох кінців і підтвердьте розміщення.", Res.string.measurement_problem_line_anchors),
    LINE_TRANSFER_STALE("Довжина креслення змінилася. Повторіть явну дію «Взяти довжину з креслення» або скасуйте її через Undo.", Res.string.measurement_problem_line_transfer_stale),
    AREA_TRANSFER_STALE("Креслення змінилося. Повторіть «Взяти кількість з креслення» або скасуйте через Undo.", Res.string.measurement_problem_area_transfer_stale),
    AREA_CAPACITY("Площа/кількість разом із нерозв'язаними об'єктами перевищує заявлену.", Res.string.measurement_problem_area_capacity),
    AREA_POINT_OUTSIDE("Точка має лежати всередині стелі.", Res.string.measurement_problem_area_point_outside),
    AREA_INVALID("Уся фігура має лежати всередині стелі, без самоперетинів і дотику до стін.", Res.string.measurement_problem_area_invalid),
    AREA_REMEASURE("Нерозв’язану фігуру потрібно повторно виміряти за стінними опорами. Перетягування не змінює збережене положення.", Res.string.measurement_problem_area_remeasure),
    AREA_MOVE_INVALID("Фігура перетинає стіну або себе. Положення не змінено.", Res.string.measurement_problem_area_move_invalid),
    AREA_CONFIRM_REMEASURE("Повторно виміряйте всі вершини/центр і радіус, потім підтвердьте.", Res.string.measurement_problem_area_confirm_remeasure),
    RECOVERY_UNCERTAIN("Результат збереження не підтверджено. Повторіть ту саму спробу або перезавантажте запис.", Res.string.measurement_problem_recovery_uncertain),
    RECOVERY_CONFLICT("Спробу не підтверджено. Чернетку збережено; перезавантажте актуальний запис перед новим Save.", Res.string.measurement_problem_recovery_conflict),
    RECOVERY_UNAVAILABLE("Перевірте результат збереження: запис зараз недоступний. Перезавантажте його перед новим записом.", Res.string.measurement_problem_recovery_unavailable),
}

@Composable
internal fun MeasurementEditProblem.displayText(): String = stringResource(label)
