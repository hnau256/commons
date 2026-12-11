package org.hnau.commons.gen.common

import com.google.devtools.ksp.symbol.KSClassDeclaration

val KSClassDeclaration.hasCompanionObject: Boolean
    get() = declarations.any { it is KSClassDeclaration && it.isCompanionObject }
