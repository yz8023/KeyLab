package com.slimenull.customsidebuttonfunctions.xposed

import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Pure reflection policy: inspect only the supplied owner, with no name fallback. */
internal object ShortcutMethodMatcher {
    fun candidates(owner: Class<*>, shortcut: Class<*>): List<Method> =
        owner.declaredMethods.filter { method ->
            !method.isSynthetic && !method.isBridge &&
                !Modifier.isAbstract(method.modifiers) && !Modifier.isNative(method.modifiers) &&
                method.parameterTypes.contentEquals(arrayOf(
                    shortcut, Boolean::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!
                )) &&
                (method.returnType == Void.TYPE || method.returnType == Boolean::class.javaPrimitiveType)
        }.sortedBy { it.toGenericString() }

    fun resolve(owner: Class<*>, shortcut: Class<*>): Method {
        val candidates = candidates(owner, shortcut)
        return candidates.singleOrNull() ?: throw NoSuchMethodException(
            "${owner.name}(${shortcut.name},boolean,int): " +
                if (candidates.isEmpty()) "no eligible method returning void/boolean; shortcuts disabled"
                else "ambiguous (${candidates.size}): ${candidates.joinToString { it.toGenericString() }}; shortcuts disabled"
        )
    }
}
