package com.niko.ai.offline.tools

import kotlin.random.Random

/**
 * A small, built-in set of original Turkish encouragement lines (study-focused). Pure, with an
 * injectable [Random] so tests are deterministic. These are Niko's own words — not quotes from any
 * person or work — so nothing here needs a network call or risks copying someone else.
 */
object Motivation {

    val LINES = listOf(
        "Bugün attığın küçük adım, yarın koca bir yolun başlangıcı olacak. Devam et!",
        "Zor gelen her konu, aslında seni bir üst seviyeye taşıyan bir basamaktır.",
        "Mola vermek de çalışmanın parçası. Derin bir nefes al, sonra kaldığın yerden devam et.",
        "Mükemmel olmak zorunda değilsin; sadece dünden bir adım önde olman yeterli.",
        "Şu an zorlanıyorsan, doğru yoldasın demektir. Kolay şeyler seni büyütmez.",
        "Odaklan: sadece önündeki tek soruya. Gerisi kendiliğinden gelecek.",
        "Yorgunsan bu, pes etme vakti değil; biraz dinlenip geri dönme vaktidir.",
        "Her tekrar, beynine 'bu önemli' der. Emeklerin boşa gitmiyor.",
        "Kendine inan; buraya kadar geldiysen, gerisini de başarırsın.",
        "Bir sayfa daha, bir soru daha. İşte başarı tam olarak böyle birikir.",
        "Hata yapmak öğrenmenin ta kendisidir. Yanlışların seni daha güçlü yapıyor.",
        "Bugünün çabası, gelecekteki rahatının tohumudur. Ekmeye devam et.",
        "Dikkatin dağıldıysa sorun değil; nazikçe geri topla ve sürdür.",
        "Küçük hedefler koy, her birini bitirdiğinde kendini kutla. Hak ediyorsun.",
        "Başlamak en zor kısımdı ve sen onu çoktan yaptın. Şimdi akışına bırak.",
        "Sen sandığından çok daha dayanıklısın. Bir hamle daha, hadi!",
    )

    fun random(rng: Random = Random.Default): String = LINES[rng.nextInt(LINES.size)]
}
