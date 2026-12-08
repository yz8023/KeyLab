package com.slimenull.customsidebuttonfunctions.xposed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutMethodMatcherTest {
    open class Shortcut
    class OtherShortcut : Shortcut()

    class Renamed {
        private fun renamed(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
        fun i(shortcut: Shortcut, enabled: Boolean, mode: Long) {}
    }

    class BooleanResult {
        fun changed(shortcut: Shortcut, enabled: Boolean, mode: Int): Boolean = true
    }

    class Ambiguous {
        fun i(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
        fun renamed(shortcut: Shortcut, enabled: Boolean, mode: Int): Boolean = true
    }

    class WrongSignatures {
        fun objectArgument(shortcut: Any, enabled: Boolean, mode: Int) {}
        fun subclassArgument(shortcut: OtherShortcut, enabled: Boolean, mode: Int) {}
        fun boxedBoolean(shortcut: Shortcut, enabled: Boolean?, mode: Int) {}
        fun boxedInt(shortcut: Shortcut, enabled: Boolean, mode: Int?) {}
        fun reordered(shortcut: Shortcut, mode: Int, enabled: Boolean) {}
        fun extra(shortcut: Shortcut, enabled: Boolean, mode: Int, extra: Int) {}
        fun boxedResult(shortcut: Shortcut, enabled: Boolean, mode: Int): Boolean? = true
        fun objectResult(shortcut: Shortcut, enabled: Boolean, mode: Int): Any = shortcut
        fun intResult(shortcut: Shortcut, enabled: Boolean, mode: Int): Int = mode
    }

    open class Parent {
        fun inherited(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
    }
    class Child : Parent()

    abstract class AbstractOwner {
        abstract fun absent(shortcut: Shortcut, enabled: Boolean, mode: Int)
    }

    class NativeOwner {
        external fun absent(shortcut: Shortcut, enabled: Boolean, mode: Int)
    }

    class StaticOwner {
        companion object {
            @JvmStatic fun renamed(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
        }
    }

    class SyntheticOwner {
        @JvmSynthetic fun generated(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
        fun eligible(shortcut: Shortcut, enabled: Boolean, mode: Int) {}
    }

    interface GenericOwner<T> {
        fun renamed(shortcut: Shortcut, enabled: Boolean, mode: Int): T
    }
    class BridgeOwner : GenericOwner<Boolean> {
        override fun renamed(shortcut: Shortcut, enabled: Boolean, mode: Int): Boolean = true
    }

    private fun failure(owner: Class<*>): String {
        try {
            ShortcutMethodMatcher.resolve(owner, Shortcut::class.java)
            throw AssertionError("Expected resolution to fail for ${owner.name}")
        } catch (expected: NoSuchMethodException) {
            return expected.message.orEmpty()
        }
    }

    @Test fun resolvesRenamedPrivateMethodWithExactParameters() {
        val method = ShortcutMethodMatcher.resolve(Renamed::class.java, Shortcut::class.java)
        assertEquals("renamed", method.name)
        assertEquals(Void.TYPE, method.returnType)
        assertEquals(Renamed::class.java, method.declaringClass)
    }

    @Test fun acceptsPrimitiveBooleanResultAndStaticMethod() {
        assertEquals(Boolean::class.javaPrimitiveType,
            ShortcutMethodMatcher.resolve(BooleanResult::class.java, Shortcut::class.java).returnType)
        assertEquals("renamed",
            ShortcutMethodMatcher.resolve(StaticOwner::class.java, Shortcut::class.java).name)
    }

    @Test fun ambiguityDisablesEvenWhenOldNameExists() {
        val message = failure(Ambiguous::class.java)
        assertTrue(message.contains("ambiguous (2)"))
        assertTrue(message.contains(".i("))
        assertTrue(message.contains(".renamed("))
        assertTrue(message.contains("shortcuts disabled"))
    }

    @Test fun rejectsWidenedBoxedReorderedExtraAndUnsupportedReturnSignatures() {
        assertTrue(failure(WrongSignatures::class.java).contains("no eligible method"))
    }

    @Test fun staysInsideDeclaredOwnerAndRejectsNonConcreteMethods() {
        for (owner in listOf(Child::class.java, AbstractOwner::class.java, NativeOwner::class.java)) {
            assertTrue(failure(owner).contains("no eligible method"))
        }
    }

    @Test fun bridgeMethodsCannotBecomeCandidates() {
        assertTrue(BridgeOwner::class.java.declaredMethods.any { it.isBridge && it.isSynthetic })
        assertFalse(ShortcutMethodMatcher.candidates(BridgeOwner::class.java, Shortcut::class.java)
            .any { it.isBridge || it.isSynthetic })
    }

    @Test fun syntheticMethodDoesNotMakeRealCandidateAmbiguous() {
        assertTrue(SyntheticOwner::class.java.declaredMethods.any { it.isSynthetic })
        assertEquals("eligible",
            ShortcutMethodMatcher.resolve(SyntheticOwner::class.java, Shortcut::class.java).name)
    }
}
