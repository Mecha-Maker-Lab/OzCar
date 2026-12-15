package com.ozcar.core.domain.di

import javax.inject.Qualifier

/** مُوزِّع العمل على الإدخال/الإخراج (ملفات، شبكة، root). يُحقن ولا يُكتب مباشرة. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** مُوزِّع العمل الحسابي. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

/** مُوزِّع الخيط الرئيسي (للواجهة وClipboardManager). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MainDispatcher

/** نطاق روتينات بعمر التطبيق، للأعمال التي يجب أن تكتمل بعد انتهاء شاشة أو جلسة (مثل إعادة التطبيق للهاتف). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
