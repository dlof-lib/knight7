package com.knight7.app

/** تقليب الصفحات بأزرار الصوت: القارئ يسجّل معالجه أثناء ظهوره، و MainActivity يمرر الضغطات إليه. */
object ReaderKeys {
    /** المعامل true = الصفحة التالية، false = السابقة. null = القارئ غير ظاهر. */
    @Volatile var handler: ((Boolean) -> Unit)? = null
}
