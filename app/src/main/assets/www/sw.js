/**
 * Copyright 2018 Google Inc. All Rights Reserved.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *     http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// If the loader is already loaded, just stop.
if (!self.define) {
  let registry = {};

  // Used for `eval` and `importScripts` where we can't get script URL by other means.
  // In both cases, it's safe to use a global var because those functions are synchronous.
  let nextDefineUri;

  const singleRequire = (uri, parentUri) => {
    uri = new URL(uri + ".js", parentUri).href;
    return registry[uri] || (
      
        new Promise(resolve => {
          if ("document" in self) {
            const script = document.createElement("script");
            script.src = uri;
            script.onload = resolve;
            document.head.appendChild(script);
          } else {
            nextDefineUri = uri;
            importScripts(uri);
            resolve();
          }
        })
      
      .then(() => {
        let promise = registry[uri];
        if (!promise) {
          throw new Error(`Module ${uri} didn’t register its module`);
        }
        return promise;
      })
    );
  };

  self.define = (depsNames, factory) => {
    const uri = nextDefineUri || ("document" in self ? document.currentScript.src : "") || location.href;
    if (registry[uri]) {
      // Module is already loading or loaded.
      return;
    }
    let exports = {};
    const require = depUri => singleRequire(depUri, uri);
    const specialDeps = {
      module: { uri },
      exports,
      require
    };
    registry[uri] = Promise.all(depsNames.map(
      depName => specialDeps[depName] || require(depName)
    )).then(deps => {
      factory(...deps);
      return exports;
    });
  };
}
define(['./workbox-afac4cd2'], (function (workbox) { 'use strict';

  self.skipWaiting();
  workbox.clientsClaim();
  /**
   * The precacheAndRoute() method efficiently caches and responds to
   * requests for URLs in the manifest.
   * See https://goo.gl/S9QRab
   */
  workbox.precacheAndRoute([{
    "url": "pwa-maskable-512x512.png",
    "revision": "82ea58787b473ebd46eb7387252bd851"
  }, {
    "url": "pwa-512x512.png",
    "revision": "b735a87a8401889a2feb615f4a736258"
  }, {
    "url": "pwa-192x192.png",
    "revision": "d4d56bf54d43b2374abdb81e650a89fa"
  }, {
    "url": "index.html",
    "revision": "abca34bc2d5267dd77d2e4db1fdc2363"
  }, {
    "url": "icon.svg",
    "revision": "1d64baecdd90b6382d42da998029ff40"
  }, {
    "url": "icon.png",
    "revision": "51bd83e9285d20b0d69f436dc93c80a8"
  }, {
    "url": "icon.ico",
    "revision": "63b6cd154feac52d6d8427f4dce9fa74"
  }, {
    "url": "apple-touch-icon.png",
    "revision": "1cb32fa186a45d4d926c91049b58f24d"
  }, {
    "url": "src/assets/images/los_city_icon_1798171041407.jpg",
    "revision": "188ad73d7d77d6e43b75256e0c05b088"
  }, {
    "url": "src/assets/images/los_city_cover_gta3_1798166525645.jpg",
    "revision": "b4c6410e68862e49d9fe0547aba1afa9"
  }, {
    "url": "assets/los_city_cover_gta3_1798166525645-iGs6-RMh.jpg",
    "revision": null
  }, {
    "url": "assets/index-kvEdZV2a.css",
    "revision": null
  }, {
    "url": "assets/index-DC0POEG8.js",
    "revision": null
  }, {
    "url": "assets/aistudio/screenshot_1_59edf7a0.png",
    "revision": null
  }, {
    "url": "assets/aistudio/image_aea6f74c_14e2491c.jpg",
    "revision": null
  }, {
    "url": "assets/aistudio/image_223dfc_e5da059f.jpg",
    "revision": null
  }, {
    "url": "assets/aistudio/Ultra_Games_49d0182d.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Screenshot_2026_1228_182159_6c1127e6.jpg",
    "revision": null
  }, {
    "url": "assets/aistudio/Screenshot_2026-12-23_07-45-46_ab9903d6.png",
    "revision": null
  }, {
    "url": "assets/aistudio/Safe_House_bb31db08.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Guns_65f48880.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_fe551637c9bca360_c07a62ac.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_f79e7241ef8d0158_f8a3394f.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_f233b9a8445a1b24_1267ac97.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_eaa2c4070f171fed_f7ad6c42.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_d3958d2349a614ae_fb01b197.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_d2f48b1759aa130a_44b633fc.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_c06deabf21ad1066_49d0182d.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_8aea4cd858ab0e83_620df757.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_6f25ab7e20763f7b_1ac3a9c8.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_570d50bca4e3ee6e_04615e4b.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_447219808ad52a6e_44594a59.jpeg",
    "revision": null
  }, {
    "url": "assets/aistudio/Gemini_Generated_Image_27e973c15f8fe15c_7856cd40.jpeg",
    "revision": null
  }, {
    "url": "apple-touch-icon.png",
    "revision": "1cb32fa186a45d4d926c91049b58f24d"
  }, {
    "url": "icon.svg",
    "revision": "1d64baecdd90b6382d42da998029ff40"
  }, {
    "url": "pwa-192x192.png",
    "revision": "d4d56bf54d43b2374abdb81e650a89fa"
  }, {
    "url": "pwa-512x512.png",
    "revision": "b735a87a8401889a2feb615f4a736258"
  }, {
    "url": "pwa-maskable-512x512.png",
    "revision": "82ea58787b473ebd46eb7387252bd851"
  }, {
    "url": "manifest.webmanifest",
    "revision": "9ea23e899f6d13643f6a2b6e558d47ac"
  }], {});
  workbox.cleanupOutdatedCaches();
  workbox.registerRoute(new workbox.NavigationRoute(workbox.createHandlerBoundToURL("index.html")));
  workbox.registerRoute(/^https:\/\/fonts\.googleapis\.com\/.*/i, new workbox.CacheFirst({
    "cacheName": "google-fonts-cache",
    plugins: [new workbox.ExpirationPlugin({
      maxEntries: 10,
      maxAgeSeconds: 31536000
    }), new workbox.CacheableResponsePlugin({
      statuses: [0, 200]
    })]
  }), 'GET');
  workbox.registerRoute(/^https:\/\/fonts\.gstatic\.com\/.*/i, new workbox.CacheFirst({
    "cacheName": "gstatic-fonts-cache",
    plugins: [new workbox.ExpirationPlugin({
      maxEntries: 10,
      maxAgeSeconds: 31536000
    }), new workbox.CacheableResponsePlugin({
      statuses: [0, 200]
    })]
  }), 'GET');

}));
