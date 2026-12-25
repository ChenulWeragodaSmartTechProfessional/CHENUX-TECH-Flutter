import 'dart:convert';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_ai/firebase_ai.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:cloud_functions/cloud_functions.dart';
import 'package:flutter/services.dart';
import 'package:google_sign_in/google_sign_in.dart';

import '../models/article.dart';

const firestoreDatabaseId =
    'ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1';
const adminEmail = 'chenuxtech@gmail.com';

class ChenuxServices {
  ChenuxServices._();

  static final auth = FirebaseAuth.instance;
  static final firestore = FirebaseFirestore.instanceFor(
    app: Firebase.app(),
    databaseId: firestoreDatabaseId,
  );
  static final functions = FirebaseFunctions.instance;
  static final googleSignIn = GoogleSignIn.instance;

  static Future<List<Article>> loadLocalArticles() async {
    final raw = await rootBundle.loadString(
      'assets/content/official_articles.json',
    );
    final records = jsonDecode(raw) as List<dynamic>;
    return records
        .whereType<Map<String, dynamic>>()
        .map(Article.fromJson)
        .toList(growable: false);
  }

  static Future<List<Article>> loadArticles() async {
    final local = await loadLocalArticles();
    final snapshot = await firestore
        .collection('articles')
        .where('published', isEqualTo: true)
        .get();
    final remote = snapshot.docs
        .map((doc) => Article.fromFirestore(doc.id, doc.data()))
        .toList();
    final localIds = local.map((article) => article.id).toSet();
    return [
      ...remote,
      ...local.where((article) => !localIds.contains(article.id)),
    ];
  }

  static Future<void> signInWithGoogle() async {
    await googleSignIn.initialize();
    final account = await googleSignIn.authenticate();
    final tokens = account.authentication;
    final credential = GoogleAuthProvider.credential(idToken: tokens.idToken);
    final result = await auth.signInWithCredential(credential);
    final user = result.user;
    if (user == null) {
      throw StateError('Google sign-in completed without a Firebase user.');
    }
    await firestore.collection('users').doc(user.uid).set({
      'userId': user.uid,
      'displayName': user.displayName ?? 'CHENUX Member',
      if (user.photoURL != null) 'photoUrl': user.photoURL,
      'preferredLanguage': 'en',
      'darkTheme': true,
      'notificationsEnabled': true,
      'updatedAt': FieldValue.serverTimestamp(),
      'createdAt': FieldValue.serverTimestamp(),
    }, SetOptions(merge: true));
  }

  static Future<void> signInWithEmail(String email, String password) async {
    await auth.signInWithEmailAndPassword(email: email, password: password);
  }

  static Future<void> createAccount(
    String email,
    String password,
    String name,
  ) async {
    final result = await auth.createUserWithEmailAndPassword(
      email: email,
      password: password,
    );
    final user = result.user;
    if (user == null) {
      throw StateError('Account creation completed without a Firebase user.');
    }
    await user.updateDisplayName(name);
    await firestore.collection('users').doc(user.uid).set({
      'userId': user.uid,
      'displayName': name,
      'preferredLanguage': 'en',
      'darkTheme': true,
      'notificationsEnabled': true,
      'totalScore': 0,
      'completedLessonsCount': 0,
      'createdAt': FieldValue.serverTimestamp(),
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  static Future<void> toggleBookmark({
    required User user,
    required String id,
    required String type,
    required String title,
    required String subtitle,
  }) async {
    final safeId = '${type}_$id'.replaceAll(RegExp(r'[^a-zA-Z0-9_-]'), '_');
    final ref = firestore
        .collection('users')
        .doc(user.uid)
        .collection('bookmarks')
        .doc(safeId);
    if ((await ref.get()).exists) {
      await ref.delete();
    } else {
      await ref.set({
        'userId': user.uid,
        'targetId': id,
        'targetType': type,
        'title': title,
        'subtitle': subtitle,
        'createdAt': FieldValue.serverTimestamp(),
      });
    }
  }

  static Future<String> generateAiReply({
    required String prompt,
    required List<Content> history,
    required String language,
  }) async {
    final model = FirebaseAI.googleAI().generativeModel(
      model: 'gemini-2.5-flash',
      systemInstruction: Content.text(
        'You are CHENUX AI, a technology guide for the CHENUX TECH app. '
        'Answer naturally in the user language (English or Sinhala). '
        'Use concise Markdown and safe, accurate technical guidance.',
      ),
    );
    final chat = model.startChat(history: history);
    final response = await chat.sendMessage(Content.text(prompt));
    final text = response.text?.trim();
    if (text == null || text.isEmpty) {
      throw StateError('The AI model returned an empty response.');
    }
    return text;
  }

  static String localGuideReply(String prompt, String language) {
    final question = prompt.length > 120 ? prompt.substring(0, 120) : prompt;
    final lower = prompt.toLowerCase();
    if (language == 'si') {
      if (lower.contains('python')) {
        return 'CHENUX මාර්ගෝපදේශය: Python ආරම්භ කිරීමට type hints, functions සහ virtual environments ඉගෙන ගන්න.\\n\\n```python\\ndef greet(name: str) -> str:\\n    return f"ආයුබෝවන් {name}"\\n```';
      }
      if (lower.contains('kotlin') ||
          lower.contains('android') ||
          lower.contains('compose')) {
        return 'CHENUX මාර්ගෝපදේශය: Android සංවර්ධනයේදී Kotlin, Coroutines, StateFlow සහ Jetpack Compose භාවිතා කරන්න. Tech Pulse සහ News හි සිංහල ලිපිද බලන්න.';
      }
      return 'CHENUX AI දේශීය මාර්ගෝපදේශය\\n\\nසජීවී AI නොමැති විටත් ඔබට ලිපි පහ, offline මෙවලම් 13 සහ Tech Pulse භාවිතා කළ හැක. ඔබ ඇසූ දේ: “$question”';
    }
    if (lower.contains('python')) {
      return 'CHENUX Local Guide: start with Python type hints, functions and virtual environments.\\n\\n```python\\ndef greet(name: str) -> str:\\n    return f"Hello, {name}"\\n```';
    }
    if (lower.contains('security') ||
        lower.contains('password') ||
        lower.contains('cyber')) {
      return 'CHENUX Local Guide\\n\\nUse unique high-entropy passwords (try Tools → Password Gen), never put private API keys in client apps, and secure Firestore with least-privilege rules.';
    }
    return 'CHENUX AI — Local Guide Mode\\n\\nLive AI is unavailable; here are five original Sinhala technology articles, 13 offline tools, and current Tech Pulse stories to explore. Your question: “$question”';
  }

  static Future<void> callFunction(
    String name, [
    Map<String, Object?> data = const {},
  ]) async {
    await functions.httpsCallable(name).call<Object?>(data);
  }

  static Future<Map<String, dynamic>> callFunctionMap(
    String name, [
    Map<String, Object?> data = const {},
  ]) async {
    final result = await functions
        .httpsCallable(name)
        .call<Map<String, dynamic>>(data);
    return result.data;
  }
}
