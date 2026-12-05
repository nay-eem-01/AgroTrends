-- Editorial starting drafts. Publishing still requires an authorized editor.
INSERT INTO grow_guides.guide AS guide (slug, draft)
SELECT slug, draft
FROM jsonb_to_recordset($launch_drafts$
[
  {
    "slug": "chilli",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PLANT",
        "group": "VEGETABLE",
        "title": "টবে মরিচ",
        "summary": "রোদ পায় এমন জায়গায় টবে একটি মরিচের চারা দিয়ে শুরু করুন।",
        "aliases": [
          "chilli",
          "chili",
          "morich",
          "কাঁচা মরিচ"
        ],
        "setups": [
          "BALCONY",
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [
          "সুস্থ চারা",
          "ছিদ্রযুক্ত টব ও পানি ঝরে এমন টবের মাটি"
        ],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "টব আর জায়গা দেখুন",
          "body": "পানি বের হওয়ার পথ ও দিনের রোদ দেখুন।"
        },
        {
          "title": "চারা বসান",
          "body": "চারার গোড়া আগের গভীরতায় রেখে মাটি আলতো চাপুন।"
        },
        {
          "title": "মাটি দেখে পানি দিন",
          "body": "উপরটা শুকাতে শুরু করলে পানি দিন এবং তলার পাত্রে পানি জমতে দেবেন না।"
        }
      ]
    }
  },
  {
    "slug": "tomato",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PLANT",
        "group": "VEGETABLE",
        "title": "টবে টমেটো",
        "summary": "ছোট জায়গায় টমেটোর জন্য কম জায়গা নেয় এমন জাত ও খুঁটি বেছে নিন।",
        "aliases": [
          "tomato",
          "tomato gach",
          "টমেটো"
        ],
        "setups": [
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [
          "চারা",
          "ছিদ্রযুক্ত টব",
          "টবের মাটি ও খুঁটি"
        ],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "জাতের পরিচয় দেখুন",
          "body": "টবের উপযোগী জাতের জন্য স্থানীয় নার্সারির সঙ্গে কথা বলুন।"
        },
        {
          "title": "খুঁটি আগে বসান",
          "body": "চারা লাগানোর সময়ই খুঁটি বসিয়ে পরে কাণ্ড আলতো করে বাঁধুন।"
        },
        {
          "title": "সমানভাবে পানি দিন",
          "body": "মাটির আর্দ্রতা নিয়মিত দেখে দিন এবং জমে থাকা পানি সরান।"
        }
      ]
    }
  },
  {
    "slug": "mint",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PLANT",
        "group": "HERB",
        "title": "টবে পুদিনা",
        "summary": "পুদিনা আলাদা টবে রাখলে এর ছড়িয়ে পড়া সহজে সামলানো যায়।",
        "aliases": [
          "mint",
          "pudina",
          "পুদিনা পাতা"
        ],
        "setups": [
          "BALCONY",
          "ROOFTOP"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "আলাদা টব নিন",
          "body": "নিচে পানি বের হওয়ার ছিদ্র আছে কি না দেখুন।"
        },
        {
          "title": "চারা বসান",
          "body": "যে জায়গায় উজ্জ্বল আলো ও কিছুটা ছায়া আছে সেখানে টব রাখুন।"
        },
        {
          "title": "আগা থেকে অল্প অল্প তুলুন",
          "body": "নতুন পাতা আসার জন্য গাছে পর্যাপ্ত পাতা রেখে দিন।"
        }
      ]
    }
  },
  {
    "slug": "pink-guava",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PLANT",
        "group": "FRUIT",
        "title": "টবে গোলাপি পেয়ারা",
        "summary": "দীর্ঘদিন থাকবে এমন টবের গাছ হিসেবে স্থানীয়ভাবে উপযুক্ত গোলাপি পেয়ারার চারা বেছে নিন।",
        "aliases": [
          "guava",
          "pink guava",
          "peyara",
          "পেয়ারা"
        ],
        "setups": [
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "টব রাখার জায়গা যাচাই করুন",
          "body": "ভেজা মাটিসহ টবের ওজন, পানি বের হওয়ার পথ ও ছাদের ধারণক্ষমতা দেখে নিন।"
        },
        {
          "title": "চারা বসান",
          "body": "নার্সারির নির্দেশনা মেনে কলমের জোড় মাটির ওপরে রাখুন।"
        },
        {
          "title": "পরিচর্যার তারিখ লিখুন",
          "body": "গাছ বসানোর তারিখ লিখে রাখুন এবং মাটি দেখে পানি দিন।"
        }
      ]
    }
  },
  {
    "slug": "marigold",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PLANT",
        "group": "FLOWER",
        "title": "টবে গাঁদা ফুল",
        "summary": "রোদ পায় এমন স্থানে ছোট জাতের গাঁদা দিয়ে ফুলের টব শুরু করুন।",
        "aliases": [
          "marigold",
          "gada",
          "genda",
          "গাঁদা"
        ],
        "setups": [
          "BALCONY",
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "সুস্থ চারা বেছে নিন",
          "body": "গোড়ায় পচন বা ভাঙা ডাল আছে কি না দেখুন।"
        },
        {
          "title": "আলো মেপে টব রাখুন",
          "body": "টবে পানি আটকে যাচ্ছে কি না খেয়াল করুন।"
        },
        {
          "title": "শুকিয়ে যাওয়া ফুল সরান",
          "body": "পরিষ্কার কাঁচি ব্যবহার করুন।"
        }
      ]
    }
  },
  {
    "slug": "low-light-balcony",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "SETUP",
        "group": "SUNLIGHT_SPACE",
        "title": "কম আলোয় বারান্দায় কী লাগাবেন",
        "summary": "আগে কতক্ষণ আলো আসে বুঝুন, তারপর গাছ বেছে নিন।",
        "aliases": [
          "low light",
          "balcony",
          "kom alo",
          "বারান্দা"
        ],
        "setups": [
          "BALCONY"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "একদিন আলো লক্ষ করুন",
          "body": "সকাল, দুপুর ও বিকেলে প্রত্যক্ষ রোদ কোথায় পড়ে লিখুন।"
        },
        {
          "title": "এক টবে শুরু করুন",
          "body": "উজ্জ্বল পরোক্ষ আলো থাকলে স্থানীয় নার্সারিতে জায়গার বর্ণনা দিয়ে কম আলো সহ্য করতে পারে এমন চারা নিন।"
        },
        {
          "title": "পাতা ও নতুন বৃদ্ধি দেখুন",
          "body": "আলো কম হলে বেশি পানি দেওয়ার আগে মাটি পরীক্ষা করুন।"
        }
      ]
    }
  },
  {
    "slug": "first-container",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "SETUP",
        "group": "CONTAINER_SOIL",
        "title": "প্রথম টব প্রস্তুত করুন",
        "summary": "চারা আনার আগে টবের পানি কোথায় যাবে ঠিক করুন।",
        "aliases": [
          "pot setup",
          "container",
          "tob",
          "টব"
        ],
        "setups": [
          "BALCONY",
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "নিষ্কাশনের ছিদ্র দেখুন",
          "body": "পানি দিয়ে খালি টব পরীক্ষা করুন।"
        },
        {
          "title": "উপযুক্ত মাটি নিন",
          "body": "টবে ব্যবহারের জন্য হালকা মিশ্রণ বেছে নিন।"
        },
        {
          "title": "নিরাপদে বসান",
          "body": "টব স্থির রাখুন এবং চলাচলের পথ বা বারান্দার কিনারায় রাখবেন না।"
        }
      ]
    }
  },
  {
    "slug": "yellowing-leaves",
    "draft": {
      "fields": {
        "language": "BN",
        "kind": "PROBLEM",
        "group": "LEAVES",
        "title": "পাতা হলুদ হলে কী দেখবেন",
        "summary": "হলুদ পাতা দেখলে আগে পানি, আলো ও পরিবর্তনের সময় যাচাই করুন।",
        "aliases": [
          "yellow leaves",
          "holud pata",
          "হলুদ পাতা"
        ],
        "setups": [
          "BALCONY",
          "ROOFTOP",
          "SMALL_PLOT"
        ],
        "materials": [],
        "care": [],
        "links": [],
        "sources": []
      },
      "steps": [
        {
          "title": "কোন পাতায় শুরু হয়েছে দেখুন",
          "body": "পুরোনো না নতুন পাতা, কয়টি পাতা এবং কবে থেকে হয়েছে লিখুন।"
        },
        {
          "title": "মাটির আর্দ্রতা ও নিষ্কাশন দেখুন",
          "body": "টবে পানি জমেছে কি না দেখুন।"
        },
        {
          "title": "একবারে একটি পরিবর্তন করুন",
          "body": "পরিবর্তনের পর লক্ষণ বাড়ছে কি না লক্ষ্য করুন। দ্রুত ছড়ালে নির্ভরযোগ্য কৃষি পরামর্শ নিন।"
        }
      ]
    }
  }
]
$launch_drafts$::jsonb) AS content(slug text, draft jsonb)
ON CONFLICT (slug) DO UPDATE SET draft = EXCLUDED.draft, draft_version = guide.draft_version + 1
WHERE guide.draft IS NULL;
