package org.hnau.commons.gen.common

import com.google.devtools.ksp.symbol.KSName

val KSName.log: String
    get() = asString()

val KSName.packageName: String
    get() {
        val full = getQualifier()
        val short = getShortName()
        return full.removeSuffix(short).dropLast(1)
    }
