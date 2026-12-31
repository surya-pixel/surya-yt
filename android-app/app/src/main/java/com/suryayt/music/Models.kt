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

enum class EqPreset(val label: String) {
    FLAT("Flat"),
    BASS_BOOST("Bass Boost"),
    VOCAL("Vocal Clarity"),
    NIGHT_DRIVE("Night Drive"),
    KUTHU("Kuthu Punch")
}

data class LyricsLine(
    val timeSec: Float,
    val text: String
)

data class LyricsPayload(
    val trackName: String,
    val artistName: String,
    val syncedLines: List<LyricsLine>,
    val plainLyrics: String
)

private fun thumb(id: String) = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

val CURATED_STATIONS = listOf(
    Station(
        id = "new-tamil",
        name = "New Tamil Hits",
        tagline = "Fresh Tamil songs & trending releases — auto-expands as you listen.",
        mood = "New Tamil",
        tracks = listOf(
            Track("b68HETiNO98", "Pavazha Malli — Sai Abhyankkar", "Think Music India", thumb("b68HETiNO98"), "5:09"),
            Track("a3Ue-LN5B9U", "Aasa Kooda — Sai Abhyankkar", "Think Music India", thumb("a3Ue-LN5B9U"), "3:49"),
            Track("OZsEX6C9djo", "O.M - FA FA FA — Sai Abhyankkar", "Divo Music", thumb("OZsEX6C9djo"), "2:55"),
            Track("VU23OPQ1Pmc", "Katchi Sera — Sai Abhyankkar", "Think Music India", thumb("VU23OPQ1Pmc"), "3:05"),
            Track("jR3rWCBeO6M", "Radhimaa — Sai Abhyankkar", "Think Music India", thumb("jR3rWCBeO6M"), "5:48"),
            Track("LT9kzvUfvsk", "Aeroplane — Paal Dabba", "Think Music India", thumb("LT9kzvUfvsk"), "3:51"),
            Track("edVZZ2w9Bkk", "Kannumuzhi — Mask | GV Prakash", "T-Series Tamil", thumb("edVZZ2w9Bkk"), "3:46"),
            Track("r7wqpSN49dY", "Cuckoo — AR Rahman", "Sony Music South", thumb("r7wqpSN49dY"), "4:11"),
            Track("6BbMethJZKo", "Mayile Video Song - Moonwalk | A R Rahman | Prabhudeva | Manoj NS", "Lahari Music and 3 more", thumb("6BbMethJZKo"), "4:33"),
            Track("Wjew3Rc1PYI", "Rathinamo - Official Music Video | Saurav Srisan | Tanisha Gnanavel | Vidhu, Yogalakshmi |", "Sony Music South", thumb("Wjew3Rc1PYI"), "3:11"),
            Track("5bKFXFgotOI", "Aura 10/10 - Video Song | Meesaya Murukku 2 | Hiphop Tamizha | Ketika Sharma | Harshath Kh", "Saregama Tamil", thumb("5bKFXFgotOI"), "2:17"),
            Track("Aze7zTyIRtk", "Aura 10/10 - Music Video | Meesaya Murukku 2 | Hiphop Tamizha | Ketika Sharma", "Saregama Tamil", thumb("Aze7zTyIRtk"), "2:21"),
            Track("Bm9lLpmPM0A", "Pattampoochi Lyric Video | Vishwanath and Sons | Suriya, Mamitha Baiju | G.V. Prakash | Ve", "Aditya Music Tamil and Sithara Entertainments", thumb("Bm9lLpmPM0A"), "4:06"),
            Track("DlZavKYK_P8", "Putaapu Gang Song - Jailer 2 | Rajinikanth | Sun Pictures | Anirudh | Nelson | Tamizh Aadh", "Sun TV", thumb("DlZavKYK_P8"), "2:42"),
            Track("HiCbeZuhYZw", "Ooroda Oththa Don Video Song | Baththa | Vijay Sethupathi | @SaiAbhyankkar| Balaji Tharane", "Think Music India", thumb("HiCbeZuhYZw"), "3:43"),
            Track("ptwUYrguUI8", "Pesamale - Official Music Video Song | Siri Xander | Arra Aria Khayal |Tamil Indie Pop", "Sony Music South", thumb("ptwUYrguUI8"), "3:27"),
            Track("ZpZZvIOcdwE", "@SaiAbhyankkar - Pavazha Malli (Unplugged) | Shruti Haasan | Vivek | Think Indie", "Think Music India", thumb("ZpZZvIOcdwE"), "1:25"),
            Track("eRu1psBpA3Y", "Anirudh vs Sai Abhyankkar 🔥 Most Viewed Songs Battle 2026 | Who Has More Views?", "Music Styles Global and SongRay", thumb("eRu1psBpA3Y"), "2:56"),
            Track("4Bsc2uI_LsM", "Oorum Blood | Dude | Pradeep Ranganathan, Mamitha | Sai Abhyankkar| Keerthiswaran|Paal Dab", "Think Music India", thumb("4Bsc2uI_LsM"), "4:29"),
            Track("n0RIgky8nzc", "Singari Lyrical Song | Dude | Pradeep Ranganathan, Mamitha Baiju | @SaiAbhyankkar | Keerth", "Think Music India", thumb("n0RIgky8nzc"), "3:35")
        )
    ),
    Station(
        id = "tamil-romantic",
        name = "Tamil Romantic Latest",
        tagline = "Latest Tamil love melodies — auto-expands as you listen.",
        mood = "Romantic",
        tracks = listOf(
            Track("067FqlIxEWA", "Dheema — Love Insurance Kompany | Anirudh", "Sony Music South", thumb("067FqlIxEWA"), "3:49"),
            Track("EvMS73TWIQA", "Urugi Urugi — Joe | Siddhu Kumar", "Think Music India", thumb("EvMS73TWIQA"), "4:10"),
            Track("pkP8YkRGNIo", "O.M - Senjudare — Sai Abhyankkar", "Divo Music", thumb("pkP8YkRGNIo"), "2:30"),
            Track("r3oAMDsC-8Y", "Eppadi Vandhaayo — Aaromaley", "Mini Music", thumb("r3oAMDsC-8Y"), "3:55"),
            Track("sphPuFUveuM", "Vaama Vaama — Idhayam Murali | Thaman", "Think Music India", thumb("sphPuFUveuM"), "3:43"),
            Track("Wjew3Rc1PYI", "Rathinamo — Tamil Indie", "Sony Music South", thumb("Wjew3Rc1PYI"), "3:11"),
            Track("MAa_8XwAVlA", "Viduthalai Part 1 - Kaattumalli Video | Vetri Maaran | Ilaiyaraaja | Soori | Vijay Sethupa", "Sony Music South", thumb("MAa_8XwAVlA"), "5:14"),
            Track("qOBCyC0khCc", "Ethir Neechal - Velicha Poove 8K/4K Video Song | Sivakarthikeyan, Priya Anand | Anirudh Ra", "Sony Music South", thumb("qOBCyC0khCc"), "3:59"),
            Track("-8i3p4HbbXA", "Journey Full video song (Tamil) | Jaanu | Govind Vasantha | Karthik Netha", "Aditya Music Tamil", thumb("-8i3p4HbbXA"), "6:27"),
            Track("tyWkDEK6mr8", "Kaadal en kaviye :- sid sriram ~lyrics~", "7Lyricals", thumb("tyWkDEK6mr8"), "5:09"),
            Track("ATElufr0OiE", "Mudhal Nee Mudivum Nee - Title Track Video Song | Darbuka Siva | Sid Sriram", "SonyMusicSouthVEVO", thumb("ATElufr0OiE"), "5:36"),
            Track("OTsOIpHd7_M", "Maara | Yaar Azhaippadhu Video Song | Ghibran | Thamarai | Sid Sriram | Dhilip Kumar", "Think Music India", thumb("OTsOIpHd7_M"), "3:33"),
            Track("b-IJaMCIhm8", "Kalla Nikkiriye | Anbil Avan | Ashok Selvan | Preity | Govind Vasantha | Sid Sriram | R.Ka", "Think Music India", thumb("b-IJaMCIhm8"), "4:03"),
            Track("nZ6CBdquM1U", "Vennila Veliye Varuvayaa - Song With Lyrics | Yuvan | Karthik | Ramba | Hariharan | HD Aud", "Saregama Tamil", thumb("nZ6CBdquM1U"), "5:17"),
            Track("sRxpsyP6ax8", "Kannai Thiranthu | Ullam HD Video Song + HD Audio | Mithun Tejaswi,Priyamani | Yuvan Shank", "UnderRated & Forgotten", thumb("sRxpsyP6ax8"), "4:36"),
            Track("CMiBZ6-S9v8", "Iragai Poley Video Song | Naan Mahaan Alla | Karthi, Kajal Aggarwal | Yuvan Shankar Raja |", "Think Music India", thumb("CMiBZ6-S9v8"), "5:23"),
            Track("WKrYtNV18NA", "Iragai Poley | Naan Mahaan Alla | Karthi | Kajal Aggarwal | Yuvan Shankar Raja | Suseenthi", "Think Music India", thumb("WKrYtNV18NA"), "5:13"),
            Track("thtAxtEuX6c", "Paiya - En Kadhal Solla Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("thtAxtEuX6c"), "4:47"),
            Track("vnsEKd5z_rA", "Kadhal Vaithu - 4K Video Song | காதல் வைத்து | Deepavali | Jayam Ravi | Bhavana | Yuvan Sh", "Ayngaran Music", thumb("vnsEKd5z_rA"), "5:14"),
            Track("LhrFFOz3ZEA", "Iragai Poley Official Video Song | Naan Mahaan Alla | Karthi | Kajal Aggarwal | Yuvan Shan", "Think Music India", thumb("LhrFFOz3ZEA"), "4:56")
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
            Track("oLgzs8nut3A", "Ullaallaa — Petta | Anirudh", "Sony Music South", thumb("oLgzs8nut3A"), "4:12"),
            Track("2qCpY38ompo", "Monica - Lyric Video| COOLIE | Superstar Rajinikanth | Sun Pictures | Lokesh | Anirudh | P", "Sun TV", thumb("2qCpY38ompo"), "3:35"),
            Track("88iypMO9H7g", "Petta - Marana Mass Official Video (Tamil) | Rajinikanth | Anirudh Ravichander", "Sony Music South", thumb("88iypMO9H7g"), "3:29"),
            Track("DlZavKYK_P8", "Putaapu Gang Song - Jailer 2 | Rajinikanth | Sun Pictures | Anirudh | Nelson | Tamizh Aadh", "Sun TV", thumb("DlZavKYK_P8"), "2:42"),
            Track("2ogKpj5QuSY", "Vedalam - Aaluma Doluma Video | Ajith | Anirudh Ravichander", "SonyMusicSouthVEVO", thumb("2ogKpj5QuSY"), "3:27"),
            Track("tFX2UvkQj44", "Kaathuvaakula Rendu Kaadhal - Dippam Dappam Video | Vijay Sethupathi, Anirudh", "SonyMusicSouthVEVO", thumb("tFX2UvkQj44"), "3:26"),
            Track("3wDiqlTNlfQ", "LEO - Naa Ready Song Video | Thalapathy Vijay | Lokesh Kanagaraj | Anirudh Ravichander", "Sony Music South", thumb("3wDiqlTNlfQ"), "4:22"),
            Track("vOt4KWjnjQs", "Arjunaru Villu – Lyrical Video | Gilli | Thalapathy Vijay | Trisha | Vidyasagar | Tamil Hi", "Universal Music South", thumb("vOt4KWjnjQs"), "4:28"),
            Track("1F3hm6MfR1k", "JAILER - Hukum Lyric Video | Superstar Rajinikanth | Sun Pictures | Anirudh | Nelson", "Sun TV", thumb("1F3hm6MfR1k"), "3:27"),
            Track("lIwhaTfqwzc", "Hunter Vantaar Video | Vettaiyan | Rajinikanth | Anirudh Ravichander | T.J.Gnanavel", "Sony Music South", thumb("lIwhaTfqwzc"), "3:14"),
            Track("OXHTlMPbX7o", "Powerhouse - Official Lyric Video | Coolie | Superstar Rajinikanth | Sun Pictures | Lokesh", "Sun TV", thumb("OXHTlMPbX7o"), "3:29"),
            Track("Fyj5wbzRPC8", "Beast Mode - Video Song | Beast | Thalapathy Vijay | Nelson | Anirudh | Sun Music", "Sun Music", thumb("Fyj5wbzRPC8"), "3:12"),
            Track("p7_GDN6r2OY", "Oruvan Oruvan - 4K Video Song | Superstar Rajinikanth | A R Rahman | Muthu | Tamil Song | ", "Sun Music", thumb("p7_GDN6r2OY"), "5:55"),
            Track("F_O4IHJBOyw", "Patak Patak (1 Min Music Video) | G.V. Prakash Kumar & Teju Ashwini | Manasvini Gopal", "Sony Music South", thumb("F_O4IHJBOyw"), "1:05"),
            Track("pEU7_SCORmA", "Dance With Me Video Song | 4K | Enakku Innoru Per Irukku Songs | GV Prakash | Sam Anton | ", "Lyca Music", thumb("pEU7_SCORmA"), "3:25")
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
            Track("VkoXNF01HdM", "Urvasi Urvasi — Kadhalan | ARR", "API Tamil Songs", thumb("VkoXNF01HdM"), "5:31"),
            Track("nFPRh10xGW8", "குறுக்கு சிறுத்தவளே | Kurukku Siruthavaley - 8K Video Song | Mudhalvan | Arjun | Shankar |", "Ayngaran Music", thumb("nFPRh10xGW8"), "5:53"),
            Track("K1V8pIv2ykg", "Kandukondain Kandukondain Video Song | Kandukondain Kandukondain | AR Rahman | Aishwarya R", "Kalaippuli S Thanu", thumb("K1V8pIv2ykg"), "4:59"),
            Track("_f8dMFzYRCE", "Guru (Tamil) - Aaruyirae Video | A.R. Rahman", "SonyMusicSouthVEVO", thumb("_f8dMFzYRCE"), "4:46"),
            Track("6BbMethJZKo", "Mayile Video Song - Moonwalk | A R Rahman | Prabhudeva | Manoj NS", "Lahari Music and 3 more", thumb("6BbMethJZKo"), "4:33"),
            Track("conk9Etl_vE", "Ennavale Adi Ennavale 4K Song | Kadhalan Video Songs | 4K Remastered | A.R.Rahman", "API Tamil Songs", thumb("conk9Etl_vE"), "4:38"),
            Track("zjK1l2CXDeQ", "Mudhalvaney - Video Song | முதல்வனே | Mudhalvan | Arjun | Shankar | A.R.Rahman | Ayngaran", "Ayngaran", thumb("zjK1l2CXDeQ"), "5:53"),
            Track("Fg3R5QU5jJE", "நதியே நதியே வீடியோ பாடல்|ரிதம் தமிழ் திரைப்படப்பாடல்கள்|அர்ஜுன்|ஏ. ஆர். ரகுமான்|பிரமிட் இச", "Pyramid Music", thumb("Fg3R5QU5jJE"), "4:54"),
            Track("dp0tSJW_xUs", "Chinna Chinna Asai Video Song | Roja Tamil Movie | A R Rahman | Minmini | Arvind Swamy | M", "Lahari Music", thumb("dp0tSJW_xUs"), "4:50"),
            Track("-AMwSaOZX9s", "Dhanush & A.R. Rahman's Adangaatha Asuran Performance 🔥 | Raayan Audio Launch - Best Mome", "Sun TV", thumb("-AMwSaOZX9s"), "4:43"),
            Track("4HUjybvm4gE", "Marghazhi Poove 8K Song | May Maadham | Vineeth | Sonali Kulkarni | Shobha Shankar | A.R.R", "Master Music Collection Songs", thumb("4HUjybvm4gE"), "6:04"),
            Track("RzXaWLEX4WI", "AR Rahman Hit Songs | En Veetu Thotathil Video Song | Gentleman Tamil Movie | Arjun | Madh", "API Tamil Songs", thumb("RzXaWLEX4WI"), "4:12"),
            Track("uknl5lNwtnk", "Pachai Nirame .. Alaipayuthey, (Kenadit Vavuniya) Blu Ray 1080p DTS.", "பெ . கெனடிற் (சேமமடு வவுனியா)", thumb("uknl5lNwtnk"), "5:33"),
            Track("cWeKD0RCYok", "Alaipayuthey Kanna Song [HD] | Alaipayuthey Movie | Karthik introduces his Potential Girl ", "AP International", thumb("cWeKD0RCYok"), "2:01"),
            Track("OHu-T6s5_u0", "Kadhal Sadugudu Video Song | Alaipayuthey Tamil Movie | Madhavan | Shalini | AR Rahman", "AP International", thumb("OHu-T6s5_u0"), "4:51"),
            Track("T8mYfvUPKtA", "Snehithane Snehithane Video Song | Alaipayuthey Tamil Movie | Madhavan | Shalini | A.R. Ra", "AP International", thumb("T8mYfvUPKtA"), "4:40"),
            Track("G6czzheNSPw", "Pachai Nirame - Alaipayuthey 4K", "4K Hits", thumb("G6czzheNSPw"), "5:31")
        )
    ),
    Station(
        id = "yuvan-vibes",
        name = "Yuvan Vibes",
        tagline = "Soulful Yuvan Shankar Raja Tamil tracks.",
        mood = "Yuvan",
        tracks = listOf(
            Track("CMiBZ6-S9v8", "Iragai Poley — Naan Mahaan Alla", "Think Music India", thumb("CMiBZ6-S9v8"), "5:23"),
            Track("oPyi9Ci78tQ", "Oru Kal Oru Kannadi — SMS", "Sun Music", thumb("oPyi9Ci78tQ"), "3:47"),
            Track("TzLN7FaorH0", "Siragugal — Sarvam", "Ayngaran Music", thumb("TzLN7FaorH0"), "4:03"),
            Track("aZIgXWEcy7s", "Yedhedo Ennangal — Pattiyal", "Mass Audios", thumb("aZIgXWEcy7s"), "4:19"),
            Track("C-aeAUmP40M", "Chinnan Sirisu — Yuvan", "SonyMusicSouthVEVO", thumb("C-aeAUmP40M"), "4:52"),
            Track("sFoLmT_pcLQ", "Oru Naalil — Pudhupettai", "Think Tapes", thumb("sFoLmT_pcLQ"), "6:33"),
            Track("vnsEKd5z_rA", "Kadhal Vaithu - 4K Video Song | காதல் வைத்து | Deepavali | Jayam Ravi | Bhavana | Yuvan Sh", "Ayngaran Music", thumb("vnsEKd5z_rA"), "5:14"),
            Track("2iix1qBff4E", "Oh Shala Oh Shala Official Video Song | Kaadhal Solla Vandhen | Yuvan Shankar Raja", "Think Music India", thumb("2iix1qBff4E"), "3:49"),
            Track("-7WOJBEcPMo", "Neethane - 4K Video Song | நீதானே | Sarvam | Arya | Trisha | Vishnuvardhan | Yuvan Shankar", "Ayngaran Music", thumb("-7WOJBEcPMo"), "3:21"),
            Track("PfunHg0U88c", "Yaaro Yarukkul -Video Song | Chennai 600028 | Shiva, Vijayalakshmi, Yuvan, Venkat Prabhu |", "Sun Music", thumb("PfunHg0U88c"), "3:35"),
            Track("BUkyx8cmeC0", "Oru Paarvaiyil - Video Song | Siva Manasula Sakthi | Yuvan Shankar Raja | Jiiva | Sun Musi", "Sun Music", thumb("BUkyx8cmeC0"), "1:18"),
            Track("8wL_ikgTThE", "Vaamanan - Aedho Saigirai Video | Jai, Priya Anand | Yuvan", "SonyMusicSouthVEVO", thumb("8wL_ikgTThE"), "4:33"),
            Track("v-hL3sks2qI", "Paiya - Thuli Thuli Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("v-hL3sks2qI"), "4:30"),
            Track("thtAxtEuX6c", "Paiya - En Kadhal Solla Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("thtAxtEuX6c"), "4:47"),
            Track("pbGTuJiC7bI", "Paiya - Poongatre Poongatre Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("pbGTuJiC7bI"), "3:39"),
            Track("FdPTVt3J4OQ", "Paiya - Suthuthey Video Song | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("FdPTVt3J4OQ"), "4:40"),
            Track("IngvLGgX-YU", "Paiya - Adada Mazhaida Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("IngvLGgX-YU"), "5:04"),
            Track("VMx0EpNb2ck", "Thuli Thuli 8K/4K 60FPS Video Song | Paiya | Karthi, Tamannah | Yuvan Shankar Raja", "Sony Music South", thumb("VMx0EpNb2ck"), "4:29"),
            Track("UeYP7909Ovg", "Paiya - Yedho Ondru Ennai Video | Karthi, Tamannah | Yuvan Shankar Raja", "SonyMusicSouthVEVO", thumb("UeYP7909Ovg"), "3:05"),
            Track("ilrP4VipjiM", "En Kadhal Solla 8K/4K Music Video Song | Paiya | Karthi, Tamannah | Yuvan Shankar Raja", "Sony Music South", thumb("ilrP4VipjiM"), "4:40")
        )
    )
)
