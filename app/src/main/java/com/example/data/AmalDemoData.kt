package com.example.data

import com.example.data.local.AuditLogEntity
import com.example.data.local.BranchEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.MembershipEntity
import com.example.data.local.MenuCategoryEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PaymentSubmissionEntity
import com.example.data.local.PlanConfigEntity
import com.example.data.local.QrScanEventEntity
import com.example.data.local.UserEntity
import com.example.data.security.EntitlementEngine
import com.example.data.security.PasswordHasher
import com.example.model.BusinessProfile
import com.example.model.DietaryTag
import com.example.model.LocalizedText
import com.example.model.MemberRole
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.SubscriptionLifecycleStatus
import com.example.model.SubscriptionPlan

/**
 * Isolated DEMO / Development fixtures for Jimma, Ethiopia.
 * Strictly tagged with isDemo = true / isDemoAccount = true so they remain separated from production records.
 */
object AmalDemoData {

  data class DemoAccountCredential(
    val label: String,
    val email: String,
    val password: String,
    val roleLabel: String,
  )

  val demoAccounts: List<DemoAccountCredential> = listOf(
    DemoAccountCredential("DEMO Owner (Kebena)", "dawit.owner@kebena.et", "KebenaDemo#2027", "Owner · Kebena Coffee House"),
    DemoAccountCredential("DEMO Manager (Invited/Active)", "sara@kebena.et", "SaraStaff#2027", "Staff Invite · Kebena Coffee House"),
    DemoAccountCredential("DEMO Menu Editor", "editor@kebena.et", "EditorDemo#2027", "Menu Editor · Kebena Coffee House"),
    DemoAccountCredential("DEMO Owner (Abay)", "hana.owner@abay.et", "AbayDemo#2027", "Owner · Abay Restaurant"),
    DemoAccountCredential("DEMO Org Admin", "org.admin@jimma-group.et", "OrgDemo#2027", "Org Admin · Jimma Hospitality Group"),
    DemoAccountCredential("DEMO Platform Admin 1", "selam.admin@amal.et", "AmalAdmin1#2027", "Platform Admin (Reviewer)"),
    DemoAccountCredential("DEMO Platform Admin 2", "founder.admin@amal.et", "AmalAdmin2#2027", "Platform Admin (Approver)"),
    DemoAccountCredential("DEMO Customer", "customer@jimma.et", "CustomerDemo#2027", "Customer Profile"),
  )

  val sevenCategories = listOf(
    LocalizedText("Coffee Houses", "ቡና ቤቶች", "Manneen Buna"),
    LocalizedText("Restaurants", "ምግብ ቤቶች", "Manneen Nyaataa"),
    LocalizedText("Hotels", "ሆቴሎች", "Hoteelota"),
    LocalizedText("Juice Shops", "ጁስ ቤቶች", "Manneen Cuunfaa"),
    LocalizedText("Fast Food", "ፈጣን ምግብ", "Nyaata Ariifachiisaa"),
    LocalizedText("Bakeries", "ዳቦ ቤቶች", "Manneen Daabboo"),
    LocalizedText("Traditional Ethiopian", "ባህላዊ ምግብ", "Nyaata Aadaa"),
  )

  val businesses: List<BusinessProfile> = listOf(
    BusinessProfile(
      id = "kebena",
      slug = "kebena-coffee-house",
      organizationId = "org_jimma_group",
      ownerUserId = "usr_dawit",
      name = "Kebena Coffee House",
      category = LocalizedText("Coffee House", "ቡና ቤት", "Mana Buna"),
      tagline = LocalizedText(
        "Single-origin Jimma roasts & warm pastries near Kochi",
        "የጅማ ልዩ ቡና እና ትኩስ ሳምቡሳ",
        "Buna Jimmaa qulqulluu fi saambuusaa ho'aa",
      ),
      isOpen = true,
      hours = "06:30 – 21:00",
      address = "Kochi Road, Jimma, Ethiopia",
      phone = "+251 47 000 1122",
      whatsappHandle = "+251911001122",
      telegramHandle = "kebenacoffee_demo",
      directTelebirr = "0911-00-1122 (DEMO)",
      directCbeBirr = "0911-00-1122 (DEMO)",
      directCbeAccount = "1000-0000-1122 (DEMO)",
      plan = SubscriptionPlan.STANDARD,
      subscriptionStatus = SubscriptionLifecycleStatus.ACTIVE,
      qrScansTotal = 1480,
      qrScans7d = 318,
      qrScans30d = 1240,
      coverInitials = "KC",
      accentHex = 0xFF15803D,
      isDemo = true,
      categories = listOf(
        MenuCategory("cat_kc_coffee", "kebena", LocalizedText("Coffee & Tea", "ቡና እና ሻይ", "Buna fi Shaayii"), 0),
        MenuCategory("cat_kc_snacks", "kebena", LocalizedText("Snacks", "መክሰስ", "Nyaata Salphaa"), 1),
        MenuCategory("cat_kc_cold", "kebena", LocalizedText("Cold Drinks", "ቀዝቃዛ መጠጥ", "Dhugaatii Qorraa"), 2),
      ),
      items = listOf(
        MenuItem(
          id = "kc_1",
          businessId = "kebena",
          categoryId = "cat_kc_coffee",
          categoryName = LocalizedText("Coffee & Tea", "ቡና እና ሻይ", "Buna fi Shaayii"),
          name = LocalizedText("Macchiato", "ማኪያቶ", "Maakiyaatoo"),
          description = LocalizedText(
            "Rich Jimma espresso layered with steamed farm milk.",
            "የጅማ ኤስፕሬሶ ከትኩስ ወተት ጋር።",
            "Buna Jimmaa aannan ho'aa waliin.",
          ),
          ingredients = "Jimma Arabica espresso, steamed cow milk, light foam",
          priceEtb = 55,
          sizeOptions = "Single ETB 55 · Double ETB 75",
          dietary = DietaryTag.NON_FASTING,
          isAvailable = true,
          viewsLast7Days = 146,
        ),
        MenuItem(
          id = "kc_2",
          businessId = "kebena",
          categoryId = "cat_kc_coffee",
          categoryName = LocalizedText("Coffee & Tea", "ቡና እና ሻይ", "Buna fi Shaayii"),
          name = LocalizedText("Spris", "ስፕሪስ", "Ispiriis"),
          description = LocalizedText(
            "Classic layered tea and spiced Ethiopian coffee.",
            "የሻይ እና የቡና ድብልቅ ስፕሪስ።",
            "Shaayii fi buna walitti makame.",
          ),
          ingredients = "Black tea decoction, Jimma roast coffee, cardamom",
          priceEtb = 60,
          sizeOptions = "Glass ETB 60",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 112,
        ),
        MenuItem(
          id = "kc_3",
          businessId = "kebena",
          categoryId = "cat_kc_coffee",
          categoryName = LocalizedText("Coffee & Tea", "ቡና እና ሻይ", "Buna fi Shaayii"),
          name = LocalizedText("Buna with Spice", "ቅመም ቡና", "Buna Mi'eessituu"),
          description = LocalizedText(
            "Traditional roasted buna infused with rue & cardamom.",
            "በጤናዳም እና ኮረሪማ የተቀመመ ባህላዊ ቡና።",
            "Buna aadaa koorarimaa fi cilaaddamaan.",
          ),
          ingredients = "Freshly roasted Limu/Jimma coffee, tena adam (rue), korarima",
          priceEtb = 35,
          sizeOptions = "Finjal ETB 35 · Jebena (4 cups) ETB 120",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 98,
        ),
        MenuItem(
          id = "kc_4",
          businessId = "kebena",
          categoryId = "cat_kc_snacks",
          categoryName = LocalizedText("Snacks", "መክሰስ", "Nyaata Salphaa"),
          name = LocalizedText("Lentil Sambusa", "የምስር ሳምቡሳ", "Saambuusaa Misiraa"),
          description = LocalizedText(
            "Crisp golden pastry filled with spiced red lentils.",
            "በቅመም የተሰራ የምስር ሳምቡሳ።",
            "Saambuusaa misira mi'eessituudhaan hojjetame.",
          ),
          ingredients = "Wheat pastry shell, split red lentils, onion, green chili, vegetable oil",
          priceEtb = 25,
          sizeOptions = "1 pc ETB 25 · 3 pcs ETB 70",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 124,
        ),
        MenuItem(
          id = "kc_5",
          businessId = "kebena",
          categoryId = "cat_kc_snacks",
          categoryName = LocalizedText("Snacks", "መክሰስ", "Nyaata Salphaa"),
          name = LocalizedText("Honey Cinnamon Roll", "የማር ዳቦ", "Daabboo Dammaa"),
          description = LocalizedText(
            "Baked fresh every morning with wild forest honey.",
            "በየጠዋቱ በደን ማር የሚጋገር።",
            "Ganama hunda damma bosonaatiin tolfama.",
          ),
          ingredients = "Wheat flour, Kaffa forest honey, butter, cinnamon",
          priceEtb = 65,
          dietary = DietaryTag.NON_FASTING,
          isAvailable = false,
          viewsLast7Days = 31,
        ),
      ),
    ),
    BusinessProfile(
      id = "abay",
      slug = "abay-restaurant",
      organizationId = "org_jimma_group",
      ownerUserId = "usr_hana",
      name = "Abay Restaurant",
      category = LocalizedText("Restaurant", "ምግብ ቤት", "Mana Nyaataa"),
      tagline = LocalizedText(
        "Authentic Ethiopian plates & fasting specials in Merkato",
        "ትክክለኛ የኢትዮጵያ ባህላዊ እና የጾም ምግቦች",
        "Nyaata aadaa Itoophiyaa fi soomaa",
      ),
      isOpen = true,
      hours = "08:00 – 22:30",
      address = "Merkato Square, Jimma",
      phone = "+251 47 000 3344",
      whatsappHandle = "+251911003344",
      telegramHandle = "abayrestaurant_demo",
      directTelebirr = "0911-00-3344 (DEMO)",
      directCbeAccount = "1000-0000-3344 (DEMO)",
      plan = SubscriptionPlan.PREMIUM,
      subscriptionStatus = SubscriptionLifecycleStatus.ACTIVE,
      qrScansTotal = 2340,
      qrScans7d = 492,
      qrScans30d = 1980,
      coverInitials = "AR",
      accentHex = 0xFF0F3D2E,
      isDemo = true,
      categories = listOf(
        MenuCategory("cat_ab_trad", "abay", LocalizedText("Traditional", "ባህላዊ", "Aadaa"), 0),
        MenuCategory("cat_ab_grill", "abay", LocalizedText("Grill", "ጥብስ", "Waddii"), 1),
        MenuCategory("cat_ab_fast", "abay", LocalizedText("Fasting Specials", "የጾም ልዩ", "Nyaata Soomaa"), 2),
      ),
      items = listOf(
        MenuItem(
          id = "ab_1",
          businessId = "abay",
          categoryId = "cat_ab_trad",
          categoryName = LocalizedText("Traditional", "ባህላዊ", "Aadaa"),
          name = LocalizedText("Shiro Tegamino", "ሽሮ ተጋሚኖ", "Shiroo Tagaaminoo"),
          description = LocalizedText(
            "Slow-simmered chickpea shiro served bubbling in clay pot with injera.",
            "በሸክላ ድስት የቀረበ ሽሮ ተጋሚኖ ከእንጀራ ጋር።",
            "Shiroo suphee keessatti bilchaate buddeena waliin.",
          ),
          ingredients = "Roasted chickpea flour, berbere, garlic, vegetable oil, teff injera",
          priceEtb = 150,
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 210,
        ),
        MenuItem(
          id = "ab_2",
          businessId = "abay",
          categoryId = "cat_ab_trad",
          categoryName = LocalizedText("Traditional", "ባህላዊ", "Aadaa"),
          name = LocalizedText("Doro Wat", "ዶሮ ወጥ", "Ittoo Lukkuu"),
          description = LocalizedText(
            "Slow-cooked berbere chicken stew with spiced kibbeh & boiled egg.",
            "በበርበሬ እና ቅቤ የተሰራ ባህላዊ ዶሮ ወጥ ከእንቁላል ጋር።",
            "Ittoo lukkuu dhadhaa fi hanqaaquu waliin.",
          ),
          ingredients = "Free-range chicken, red onions, berbere, spiced kibbeh, boiled egg, injera",
          priceEtb = 380,
          dietary = DietaryTag.NON_FASTING,
          isAvailable = true,
          viewsLast7Days = 175,
        ),
        MenuItem(
          id = "ab_3",
          businessId = "abay",
          categoryId = "cat_ab_grill",
          categoryName = LocalizedText("Grill", "ጥብስ", "Waddii"),
          name = LocalizedText("Shekla Tibs", "የሸክላ ጥብስ", "Waddii Suphee"),
          description = LocalizedText(
            "Sizzling beef strips with rosemary, jalapeño, and mitmita.",
            "ትኩስ የበሬ ሥጋ ጥብስ በሸክላ ከሮዝሜሪ ጋር።",
            "Foon sangaa waddii mi'eessituu waliin.",
          ),
          ingredients = "Tender beef cubes, rosemary, onion, green chili, awaze & mitmita",
          priceEtb = 320,
          dietary = DietaryTag.NON_FASTING,
          isAvailable = true,
          viewsLast7Days = 190,
        ),
        MenuItem(
          id = "ab_4",
          businessId = "abay",
          categoryId = "cat_ab_fast",
          categoryName = LocalizedText("Fasting Specials", "የጾም ልዩ", "Nyaata Soomaa"),
          name = LocalizedText("Fasting Platter (Beyaynetu)", "በያይነቱ የጾም", "Bayaayinatuu Soomaa"),
          description = LocalizedText(
            "Colorful sampler of misir, kik alicha, gomen, and beetroot.",
            "ምስር፣ ክክ፣ ጎመን እና ቀይ ሥር በአንድ ላይ።",
            "Misira, kikii, raafuu fi hundee diimaa.",
          ),
          ingredients = "Misir wat, kik alicha, collard greens, beetroot salad, teff injera",
          priceEtb = 200,
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 230,
        ),
      ),
    ),
    BusinessProfile(
      id = "genet",
      slug = "genet-bakery",
      organizationId = null,
      ownerUserId = "usr_genet",
      name = "Genet Bakery",
      category = LocalizedText("Bakery", "ዳቦ ቤት", "Mana Daabboo"),
      tagline = LocalizedText(
        "Fresh morning loaves, celebration cakes & spiced kolo packs",
        "ትኩስ ዳቦ፣ የልደት ኬክ እና ቆሎ",
        "Daabboo ho'aa, keekii fi qolloo",
      ),
      isOpen = true,
      hours = "06:00 – 20:00",
      address = "Awetu Mendera, Jimma",
      phone = "+251 47 000 5566",
      telegramHandle = "genetbakery_demo",
      directCbeBirr = "0911-00-5566 (DEMO)",
      plan = SubscriptionPlan.STANDARD,
      subscriptionStatus = SubscriptionLifecycleStatus.ACTIVE,
      qrScansTotal = 720,
      qrScans7d = 164,
      qrScans30d = 610,
      coverInitials = "GB",
      accentHex = 0xFFD97706,
      isDemo = true,
      categories = listOf(
        MenuCategory("cat_gb_bread", "genet", LocalizedText("Breads", "ዳቦ", "Daabboo"), 0),
        MenuCategory("cat_gb_cake", "genet", LocalizedText("Cakes", "ኬክ", "Keekii"), 1),
        MenuCategory("cat_gb_pack", "genet", LocalizedText("Packs", "ፓኬት", "Qophii"), 2),
      ),
      items = listOf(
        MenuItem(
          id = "gb_1",
          businessId = "genet",
          categoryId = "cat_gb_bread",
          categoryName = LocalizedText("Breads", "ዳቦ", "Daabboo"),
          name = LocalizedText("Golden Crust Bread", "ትኩስ ነጭ ዳቦ", "Daabboo Ho'aa"),
          description = LocalizedText(
            "Soft inside, crisp crust — baked every 2 hours.",
            "በየሁለት ሰዓቱ የሚጋገር ትኩስ ዳቦ።",
            "Sa'aatii lama lamaan tolfama.",
          ),
          ingredients = "Wheat flour, baker's yeast, sea salt, nigella seeds",
          priceEtb = 45,
          sizeOptions = "Small ETB 45 · Family Loaf ETB 85",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 88,
        ),
        MenuItem(
          id = "gb_2",
          businessId = "genet",
          categoryId = "cat_gb_cake",
          categoryName = LocalizedText("Cakes", "ኬክ", "Keekii"),
          name = LocalizedText("Birthday Cake Order", "የልደት ኬክ ትዕዛዝ", "Keekii Guyyaa Dhalootaa"),
          description = LocalizedText(
            "Custom vanilla or chocolate celebration cake (24h notice).",
            "በትዕዛዝ የሚሰራ የልደት ኬክ (ከ24 ሰዓት በፊት)።",
            "Keekii aannaniifi chokoleetii ajajaan tolfamu.",
          ),
          ingredients = "Flour, fresh eggs, cream, vanilla or cocoa",
          priceEtb = 1450,
          sizeOptions = "1 kg ETB 1,450 · 2 kg ETB 2,600",
          dietary = DietaryTag.NON_FASTING,
          isAvailable = true,
          viewsLast7Days = 64,
        ),
        MenuItem(
          id = "gb_3",
          businessId = "genet",
          categoryId = "cat_gb_pack",
          categoryName = LocalizedText("Packs", "ፓኬት", "Qophii"),
          name = LocalizedText("Roasted Kolo Pack", "የተቆላ ቆሎ ፓኬት", "Qolloo Qophaa'e"),
          description = LocalizedText(
            "Crunchy spiced barley, chickpeas, and peanuts.",
            "ገብስ፣ ሽምብራ እና ለውዝ የተቀላቀለ ቆሎ።",
            "Garbuu, shumburaa fi lawuzii qophaa'e.",
          ),
          ingredients = "Roasted barley, chickpeas, roasted peanuts, spiced salt",
          priceEtb = 110,
          sizeOptions = "250g ETB 110 · 500g ETB 200",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 77,
        ),
      ),
    ),
    BusinessProfile(
      id = "grand_hotel",
      slug = "jimma-grand-hotel",
      organizationId = "org_jimma_group",
      ownerUserId = "usr_org_admin",
      name = "Jimma Grand Hotel",
      category = LocalizedText("Hotel", "ሆቴል", "Hoteela"),
      tagline = LocalizedText(
        "Digital hotel profile · Room rates & amenities (Hotel ops = FUTURE)",
        "የሆቴል መረጃ እና የክፍል ዋጋዎች",
        "Odeeffannoo hoteelaa fi gatii kutaa",
      ),
      isOpen = true,
      hours = "24 Hours",
      address = "Jimma Airport Blvd",
      phone = "+251 47 000 7788",
      whatsappHandle = "+251911007788",
      directCbeAccount = "1000-0000-7788 (DEMO)",
      plan = SubscriptionPlan.PREMIUM_PLUS,
      subscriptionStatus = SubscriptionLifecycleStatus.ACTIVE,
      qrScansTotal = 990,
      qrScans7d = 215,
      qrScans30d = 840,
      coverInitials = "JG",
      accentHex = 0xFF08261B,
      isHotelPreview = true,
      isDemo = true,
      categories = listOf(
        MenuCategory("cat_jg_rooms", "grand_hotel", LocalizedText("Room Types", "ክፍሎች", "Kutaalee"), 0),
      ),
      items = listOf(
        MenuItem(
          id = "jg_1",
          businessId = "grand_hotel",
          categoryId = "cat_jg_rooms",
          categoryName = LocalizedText("Room Types", "ክፍሎች", "Kutaalee"),
          name = LocalizedText("Deluxe Garden Room", "ዲላክስ ክፍል", "Kutaa Dilaaksii"),
          description = LocalizedText(
            "King bed, fast Wi-Fi, complimentary Jimma breakfast.",
            "ትልቅ አልጋ፣ ዋይፋይ እና የጠዋት ቁርስ ያካተተ።",
            "Siree guddaa, Wi-Fi fi ciree ganamaa qaba.",
          ),
          ingredients = "King bed, en-suite bath, fiber Wi-Fi, breakfast included",
          priceEtb = 3200,
          sizeOptions = "Per Night · Booking = FUTURE",
          dietary = DietaryTag.NONE,
          isAvailable = true,
          viewsLast7Days = 95,
        ),
        MenuItem(
          id = "jg_2",
          businessId = "grand_hotel",
          categoryId = "cat_jg_rooms",
          categoryName = LocalizedText("Room Types", "ክፍሎች", "Kutaalee"),
          name = LocalizedText("Executive Suite", "ኤግዚኪዩቲቭ ስዊት", "Kutaa Igzikiyuutivii"),
          description = LocalizedText(
            "Separate lounge, balcony view, airport shuttle included.",
            "የእንግዳ ማረፊያ ክፍል እና የአውሮፕላን ማረፊያ ትራንስፖርት።",
            "Kutaa boqonnaa fi geejjiba buufata xiyyaaraa.",
          ),
          ingredients = "Private lounge, balcony, airport pickup",
          priceEtb = 5400,
          sizeOptions = "Per Night · Booking = FUTURE",
          dietary = DietaryTag.NONE,
          isAvailable = true,
          viewsLast7Days = 52,
        ),
      ),
    ),
    BusinessProfile(
      id = "sweet_mango",
      slug = "sweet-mango-juice",
      organizationId = null,
      ownerUserId = "usr_mango",
      name = "Sweet Mango Juice Bar",
      category = LocalizedText("Juice Shop", "ጁስ ቤት", "Mana Cuunfaa"),
      tagline = LocalizedText(
        "Fresh layered Jimma avocado & mango smoothies",
        "ትኩስ የአቮካዶ እና ማንጎ ጁስ",
        "Cuunfaa avokaadoo fi maangoo haaraa",
      ),
      isOpen = false,
      hours = "09:00 – 20:30",
      address = "Hermata Street, Jimma",
      phone = "+251 47 000 9900",
      whatsappHandle = "+251911009900",
      directTelebirr = "0911-00-9900 (DEMO)",
      plan = SubscriptionPlan.STANDARD,
      subscriptionStatus = SubscriptionLifecycleStatus.ACTIVE,
      qrScansTotal = 610,
      qrScans7d = 142,
      qrScans30d = 530,
      coverInitials = "SM",
      accentHex = 0xFF22C55E,
      isDemo = true,
      categories = listOf(
        MenuCategory("cat_sm_layered", "sweet_mango", LocalizedText("Layered Juices", "ድብልቅ ጁስ", "Cuunfaa Walmakaa"), 0),
        MenuCategory("cat_sm_smoothie", "sweet_mango", LocalizedText("Smoothies", "ስሙዚ", "Ismuuzii"), 1),
      ),
      items = listOf(
        MenuItem(
          id = "sm_1",
          businessId = "sweet_mango",
          categoryId = "cat_sm_layered",
          categoryName = LocalizedText("Layered Juices", "ድብልቅ ጁስ", "Cuunfaa Walmakaa"),
          name = LocalizedText("Avocado & Mango Layered Juice", "አቮካዶ እና ማንጎ ስፕሪስ", "Cuunfaa Avokaadoo fi Maangoo"),
          description = LocalizedText(
            "Thick fresh avocado, ripe mango & lime squeeze — zero added sugar.",
            "ትኩስ አቮካዶ እና ማንጎ ያለ ስኳር የተዘጋጀ።",
            "Avokaadoo fi maangoo qulqulluu sukkaara malee.",
          ),
          ingredients = "Fresh Jimma avocado, ripe mango, lime juice",
          priceEtb = 95,
          sizeOptions = "Regular 350ml ETB 95 · Large 500ml ETB 130",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 132,
        ),
        MenuItem(
          id = "sm_2",
          businessId = "sweet_mango",
          categoryId = "cat_sm_smoothie",
          categoryName = LocalizedText("Smoothies", "ስሙዚ", "Ismuuzii"),
          name = LocalizedText("Papaya Ginger Cooler", "ፓፓያ በዝንጅብል", "Paappaayaa Jinjibilaan"),
          description = LocalizedText(
            "Chilled sweet papaya blended with fresh ginger root.",
            "ቀዝቃዛ ፓፓያ ከትኩስ ዝንጅብል ጋር።",
            "Paappaayaa qorraa jinjibila haaraa waliin.",
          ),
          ingredients = "Ripe papaya, fresh ginger root, chilled water",
          priceEtb = 85,
          sizeOptions = "Regular ETB 85 · Large ETB 115",
          dietary = DietaryTag.FASTING,
          isAvailable = true,
          viewsLast7Days = 71,
        ),
      ),
    ),
  )

  fun seedUsers(now: Long): List<UserEntity> = listOf(
    UserEntity("usr_dawit", "dawit.owner@kebena.et", PasswordHasher.hashPassword("KebenaDemo#2027"), "Dawit Bekele", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_sara", "sara@kebena.et", PasswordHasher.hashPassword("SaraStaff#2027"), "Sara Tadesse", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_editor", "editor@kebena.et", PasswordHasher.hashPassword("EditorDemo#2027"), "Beka Alemu", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_hana", "hana.owner@abay.et", PasswordHasher.hashPassword("AbayDemo#2027"), "Hana Girma", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_genet", "genet.owner@bakery.et", PasswordHasher.hashPassword("GenetDemo#2027"), "Genet Tesfaye", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_mango", "mango.owner@jimma.et", PasswordHasher.hashPassword("MangoDemo#2027"), "Yonas Kebede", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_org_admin", "org.admin@jimma-group.et", PasswordHasher.hashPassword("OrgDemo#2027"), "Tola Gemechu", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_selam", "selam.admin@amal.et", PasswordHasher.hashPassword("AmalAdmin1#2027"), "Selam Tesfaye", isPlatformAdmin = true, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_founder", "founder.admin@amal.et", PasswordHasher.hashPassword("AmalAdmin2#2027"), "Abebe T.", isPlatformAdmin = true, isDemoAccount = true, createdAtMillis = now),
    UserEntity("usr_customer", "customer@jimma.et", PasswordHasher.hashPassword("CustomerDemo#2027"), "Meron Chala", isPlatformAdmin = false, isDemoAccount = true, createdAtMillis = now),
  )

  fun seedOrganizations(now: Long): List<OrganizationEntity> = listOf(
    OrganizationEntity(
      id = "org_jimma_group",
      name = "Jimma Hospitality Group (DEMO)",
      slug = "jimma-hospitality-group",
      ownerUserId = "usr_org_admin",
      createdAtMillis = now,
    ),
  )

  fun seedBranches(): List<BranchEntity> = listOf(
    BranchEntity("br_kebena_kochi", "org_jimma_group", "kebena", "Kebena Kochi Flagship", "KCH-01", "Kochi Road, Jimma", 2),
    BranchEntity("br_abay_merkato", "org_jimma_group", "abay", "Abay Merkato Kitchen", "MRK-01", "Merkato Square, Jimma", 3),
    BranchEntity("br_grand_airport", "org_jimma_group", "grand_hotel", "Grand Hotel Airport Blvd", "AIR-01", "Jimma Airport Blvd", 4),
  )

  fun seedMemberships(now: Long): List<MembershipEntity> = listOf(
    MembershipEntity("mem_dawit_kebena", "kebena", "usr_dawit", "dawit.owner@kebena.et", "Dawit Bekele", MemberRole.OWNER.name, "ACTIVE", now),
    MembershipEntity("mem_sara_kebena", "kebena", "usr_sara", "sara@kebena.et", "Sara Tadesse", MemberRole.MANAGER.name, "PENDING", now),
    MembershipEntity("mem_editor_kebena", "kebena", "usr_editor", "editor@kebena.et", "Beka Alemu", MemberRole.MENU_EDITOR.name, "ACTIVE", now),
    MembershipEntity("mem_hana_abay", "abay", "usr_hana", "hana.owner@abay.et", "Hana Girma", MemberRole.OWNER.name, "ACTIVE", now),
    MembershipEntity("mem_genet_bakery", "genet", "usr_genet", "genet.owner@bakery.et", "Genet Tesfaye", MemberRole.OWNER.name, "ACTIVE", now),
    MembershipEntity("mem_mango_bar", "sweet_mango", "usr_mango", "mango.owner@jimma.et", "Yonas Kebede", MemberRole.OWNER.name, "ACTIVE", now),
    MembershipEntity("mem_org_admin", "grand_hotel", "usr_org_admin", "org.admin@jimma-group.et", "Tola Gemechu", MemberRole.ORG_ADMIN.name, "ACTIVE", now),
  )

  fun seedBusinessEntities(): List<BusinessEntity> = businesses.map { b ->
    BusinessEntity(
      id = b.id,
      slug = b.slug,
      organizationId = b.organizationId,
      ownerUserId = b.ownerUserId,
      name = b.name,
      categoryEn = b.category.en,
      categoryAm = b.category.am,
      categoryOm = b.category.om,
      taglineEn = b.tagline.en,
      taglineAm = b.tagline.am,
      taglineOm = b.tagline.om,
      isOpen = b.isOpen,
      hours = b.hours,
      address = b.address,
      phone = b.phone,
      whatsappHandle = b.whatsappHandle,
      telegramHandle = b.telegramHandle,
      coverImageUri = b.coverImageUri,
      directTelebirr = b.directTelebirr,
      directCbeBirr = b.directCbeBirr,
      directCbeAccount = b.directCbeAccount,
      planName = b.plan.name,
      subscriptionStatusName = b.subscriptionStatus.name,
      subscriptionExpiresAtMillis = b.subscriptionExpiresAtMillis,
      qrScansBaselineTotal = b.qrScansTotal,
      qrScansBaseline7d = b.qrScans7d,
      qrScansBaseline30d = b.qrScans30d,
      coverInitials = b.coverInitials,
      accentHex = b.accentHex,
      isHotelPreview = b.isHotelPreview,
      isDemo = b.isDemo,
      onboardingStep = 5,
    )
  }

  fun seedCategories(): List<MenuCategoryEntity> =
    businesses.flatMap { b ->
      b.categories.map { c ->
        MenuCategoryEntity(c.id, b.id, c.name.en, c.name.am, c.name.om, c.sortOrder)
      }
    }

  fun seedMenuItems(): List<MenuItemEntity> =
    businesses.flatMap { b ->
      b.items.map { i ->
        MenuItemEntity(
          id = i.id,
          businessId = b.id,
          categoryId = i.categoryId,
          categoryNameEn = i.categoryName.en,
          categoryNameAm = i.categoryName.am,
          categoryNameOm = i.categoryName.om,
          nameEn = i.name.en,
          nameAm = i.name.am,
          nameOm = i.name.om,
          descEn = i.description.en,
          descAm = i.description.am,
          descOm = i.description.om,
          ingredients = i.ingredients,
          priceEtb = i.priceEtb,
          sizeOptions = i.sizeOptions,
          dietaryName = i.dietary.name,
          mainImageUri = i.mainImageUri,
          galleryUrisCsv = i.galleryImageUris.joinToString("|"),
          promoVideoUri = i.promoVideoUri,
          isAvailable = i.isAvailable,
          viewsBaseline7d = i.viewsLast7Days,
        )
      }
    }

  fun seedPlanConfigs(): List<PlanConfigEntity> =
    EntitlementEngine.defaultConfigs.values.map {
      PlanConfigEntity(
        planName = it.plan.name,
        maxProducts = it.maxProducts,
        maxBranches = it.maxBranches,
        maxVideos = it.maxVideos,
        monthlyPriceEtb = it.monthlyPriceEtb,
        pendingFounderApproval = it.plan == SubscriptionPlan.STANDARD,
      )
    }

  fun seedPaymentSubmissions(now: Long): List<PaymentSubmissionEntity> = listOf(
    PaymentSubmissionEntity(
      id = "pay_101",
      businessId = "kebena",
      businessName = "Kebena Coffee House",
      submittedByUserId = "usr_dawit",
      requestedPlanName = SubscriptionPlan.PREMIUM.name,
      referenceCode = "AMAL-JIM-8492",
      amountEtb = "Configurable pilot fee",
      bankName = "Commercial Bank of Ethiopia",
      receiptImageUri = null,
      submittedAtMillis = now - 3_600_000L,
      hasDuplicateWarning = false,
      status = "PENDING_REVIEW",
      rejectionReason = null,
      reviewedByUserId = null,
      reviewedByEmail = null,
    ),
    PaymentSubmissionEntity(
      id = "pay_102",
      businessId = "genet",
      businessName = "Genet Bakery",
      submittedByUserId = "usr_genet",
      requestedPlanName = SubscriptionPlan.PREMIUM.name,
      referenceCode = "AMAL-JIM-7710",
      amountEtb = "Configurable pilot fee",
      bankName = "Awash Bank",
      receiptImageUri = null,
      submittedAtMillis = now - 86_400_000L,
      hasDuplicateWarning = true,
      status = "PENDING_REVIEW",
      rejectionReason = null,
      reviewedByUserId = null,
      reviewedByEmail = null,
    ),
  )

  fun seedScanEvents(now: Long): List<QrScanEventEntity> = listOf(
    QrScanEventEntity("scn_1", "kebena", "OM", "QR", now - 7_200_000L),
    QrScanEventEntity("scn_2", "kebena", "OM", "QR", now - 5_400_000L),
    QrScanEventEntity("scn_3", "kebena", "AM", "QR", now - 3_600_000L),
    QrScanEventEntity("scn_4", "kebena", "EN", "DIRECT", now - 1_800_000L),
    QrScanEventEntity("scn_5", "abay", "AM", "QR", now - 2_400_000L),
  )

  fun seedAuditLogs(now: Long): List<AuditLogEntity> = listOf(
    AuditLogEntity("aud_1", "selam.admin@amal.et", null, "Viewed tenant list (metadata only)", "Directory", now - 1_800_000L, "196.188.x.12"),
    AuditLogEntity("aud_2", "dawit.owner@kebena.et", "kebena", "Uploaded private bank transfer submission", "AMAL-JIM-8492", now - 3_600_000L, "196.188.x.84"),
    AuditLogEntity("aud_3", "dawit.owner@kebena.et", "kebena", "Invited staff member as MANAGER", "sara@kebena.et", now - 86_400_000L, "196.188.x.84"),
    AuditLogEntity("aud_4", "founder.admin@amal.et", null, "Rate limiter blocked repeated auth probes", "Auth Guard", now - 108_000_000L, "102.213.x.49"),
  )
}
