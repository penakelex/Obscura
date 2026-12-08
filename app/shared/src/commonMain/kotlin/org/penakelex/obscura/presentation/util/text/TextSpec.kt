package org.penakelex.obscura.presentation.util.text

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

data class TextSpec(
    val resource: StringResource,
    val args: List<Any> = emptyList(),
)

@Composable
fun TextSpec.resolve(): String {
    val resolvedArgs = args.map { arg -> if (arg is StringResource) stringResource(arg) else arg }
    return stringResource(resource, *resolvedArgs.toTypedArray())
}

suspend fun TextSpec.resolveText(): String {
    val resolvedArgs = args.map { arg -> if (arg is StringResource) getString(arg) else arg }
    return getString(resource, *resolvedArgs.toTypedArray())
}
