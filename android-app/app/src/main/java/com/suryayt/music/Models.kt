package com.suryayt.music

data class Track(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnail: String,
    val duration: String
)

data class Station(
    val id: String,
    val name: String,
    val tagline: String,
    val mood: String,
    val tracks: List<Track>
)

data class Playlist(
    val id: String,
    val title: String,
    val tracks: List<Track>
)

enum class AppTab(val label: String) {
    DISCOVER("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
    QUEUE("Queue")
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class StreamQuality(val label: String, val ytLevel: String, val badge: String) {
    AUTO("AUTO", "default", "48kHz AUTO"),
    HIGH("HIGH", "hd1080", "HQ 48kHz"),
    MEDIUM("MED", "medium", "128k MED"),
    LOW("SAVER", "small", "64k LOW")
}

private fun thumb(id: String) = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

val CURATED_STATIONS = listOf(
    Station(
        id = "new-tamil",
        name = "New Tamil Hits",
        tagline = "Fresh Tamil singles & trending releases — individual songs only.",
        mood = "New Tamil",
        tracks = listOf(
            Track("b68HETiNO98", "Pavazha Malli — Sai Abhyankkar", "Think Music India", thumb("b68HETiNO98"), "5:09"),
            Track("a3Ue-LN5B9U", "Aasa Kooda — Sai Abhyankkar", "Think Music India", thumb("a3Ue-LN5B9U"), "3:49"),
            Track("OZsEX6C9djo", "O.M - FA FA FA — Sai Abhyankkar", "Divo Music", thumb("OZsEX6C9djo"), "2:55"),
            Track("VU23OPQ1Pmc", "Katchi Sera — Sai Abhyankkar", "Think Music India", thumb("VU23OPQ1Pmc"), "3:05"),
            Track("jR3rWCBeO6M", "Radhimaa — Sai Abhyankkar", "Think Music India", thumb("jR3rWCBeO6M"), "5:48"),
            Track("LT9kzvUfvsk", "Aeroplane — Paal Dabba", "Think Music India", thumb("LT9kzvUfvsk"), "3:51"),
            Track("edVZZ2w9Bkk", "Kannumuzhi — Mask | GV Prakash", "T-Series Tamil", thumb("edVZZ2w9Bkk"), "3:46"),
            Track("r7wqpSN49dY", "Cuckoo — AR Rahman", "Sony Music South", thumb("r7wqpSN49dY"), "4:11")
        )
    ),
    Station(
        id = "tamil-romantic",
        name = "Tamil Romantic Latest",
        tagline = "Latest Tamil love singles & soothing melodies.",
        mood = "Romantic",
        tracks = listOf(
            Track("067FqlIxEWA", "Dheema — Love Insurance Kompany | Anirudh", "Sony Music South", thumb("067FqlIxEWA"), "3:49"),
            Track("EvMS73TWIQA", "Urugi Urugi — Joe | Siddhu Kumar", "Think Music India", thumb("EvMS73TWIQA"), "4:10"),
            Track("pkP8YkRGNIo", "O.M - Senjudare — Sai Abhyankkar", "Divo Music", thumb("pkP8YkRGNIo"), "2:30"),
            Track("r3oAMDsC-8Y", "Eppadi Vandhaayo — Aaromaley", "Mini Music", thumb("r3oAMDsC-8Y"), "3:55"),
            Track("sphPuFUveuM", "Vaama Vaama — Idhayam Murali | Thaman", "Think Music India", thumb("sphPuFUveuM"), "3:43"),
            Track("Wjew3Rc1PYI", "Rathinamo — Tamil Indie", "Sony Music South", thumb("Wjew3Rc1PYI"), "3:11")
        )
    ),
    Station(
        id = "tamil-energetic",
        name = "Tamil Energetic & Kuthu",
        tagline = "High-voltage Tamil dance tracks & mass beats.",
        mood = "Energetic",
        tracks = listOf(
            Track("KUN5Uf9mObQ", "Arabic Kuthu — Beast | Anirudh", "Sun TV", thumb("KUN5Uf9mObQ"), "4:42"),
            Track("neOasLBWoy0", "Monica — Coolie | Anirudh", "Sun TV", thumb("neOasLBWoy0"), "3:06"),
            Track("5WsUIeNAtbM", "Manasilaayo — Vettaiyan | Anirudh", "Sony Music South", thumb("5WsUIeNAtbM"), "4:00"),
            Track("IQiZgElywYs", "Kalasala Kalasala — Osthe | Thaman", "Sony Music South", thumb("IQiZgElywYs"), "3:59"),
            Track("BWx7MdyGr1A", "Pottu Thakku — Kuththu | Srikanth Deva", "Think Tapes", thumb("BWx7MdyGr1A"), "5:11"),
            Track("oLgzs8nut3A", "Ullaallaa — Petta | Anirudh", "Sony Music South", thumb("oLgzs8nut3A"), "4:12")
        )
    ),
    Station(
        id = "arr-classics",
        name = "A.R. Rahman Classics",
        tagline = "Evergreen Tamil melodies & studio favorites.",
        mood = "ARR",
        tracks = listOf(
            Track("TeC_6Dsvw24", "Enna Vilai — Kadhalar Dhinam | ARR", "Ayngaran Music", thumb("TeC_6Dsvw24"), "6:36"),
            Track("tyrXCkvmyHs", "Kadhalikkum — Kadhalan | ARR", "API Tamil Songs", thumb("tyrXCkvmyHs"), "4:53"),
            Track("v48sVe2Yt7Y", "Ottagathai Kattiko — Gentleman | ARR", "AP International", thumb("v48sVe2Yt7Y"), "5:18"),
            Track("VkoXNF01HdM", "Urvasi Urvasi — Kadhalan | ARR", "API Tamil Songs", thumb("VkoXNF01HdM"), "5:31")
        )
    ),
    Station(
        id = "yuvan-vibes",
        name = "Yuvan Vibes",
        tagline = "Soulful Yuvan Shankar Raja single tracks.",
        mood = "Yuvan",
        tracks = listOf(
            Track("CMiBZ6-S9v8", "Iragai Poley — Naan Mahaan Alla", "Think Music India", thumb("CMiBZ6-S9v8"), "5:23"),
            Track("oPyi9Ci78tQ", "Oru Kal Oru Kannadi — SMS", "Sun Music", thumb("oPyi9Ci78tQ"), "3:47"),
            Track("TzLN7FaorH0", "Siragugal — Sarvam", "Ayngaran Music", thumb("TzLN7FaorH0"), "4:03"),
            Track("aZIgXWEcy7s", "Yedhedo Ennangal — Pattiyal", "Mass Audios", thumb("aZIgXWEcy7s"), "4:19"),
            Track("C-aeAUmP40M", "Chinnan Sirisu — Yuvan", "SonyMusicSouthVEVO", thumb("C-aeAUmP40M"), "4:52"),
            Track("sFoLmT_pcLQ", "Oru Naalil — Pudhupettai", "Think Tapes", thumb("sFoLmT_pcLQ"), "6:33")
        )
    )
)
