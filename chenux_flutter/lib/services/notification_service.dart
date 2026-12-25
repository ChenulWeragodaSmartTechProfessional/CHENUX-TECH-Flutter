import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:crypto/crypto.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:flutter/foundation.dart';

import 'firebase_services.dart';

class NotificationService {
  NotificationService._();

  static final _local = FlutterLocalNotificationsPlugin();
  static StreamSubscription<RemoteMessage>? _messageSubscription;
  static StreamSubscription<RemoteMessage>? _tapSubscription;
  static StreamSubscription<String>? _tokenSubscription;
  static String? _activeUid;
  static VoidCallback? _onNotificationTap;

  static const _channels = <String, AndroidNotificationChannel>{
    'breaking': AndroidNotificationChannel(
      'pulse_breaking',
      'Breaking Tech News',
      description: 'Verified breaking technology news and critical alerts.',
      importance: Importance.high,
    ),
    'digest': AndroidNotificationChannel(
      'pulse_digest',
      'Daily Tech Digest',
      description: 'Daily summaries of verified technology news.',
      importance: Importance.defaultImportance,
    ),
    'event': AndroidNotificationChannel(
      'pulse_events',
      'Events and Product Releases',
      description: 'Technology event and product launch reminders.',
      importance: Importance.defaultImportance,
    ),
    'announcement': AndroidNotificationChannel(
      'pulse_updates',
      'CHENUX TECH Pulse Updates',
      description: 'Curated CHENUX TECH Pulse updates.',
      importance: Importance.defaultImportance,
    ),
  };

  static Future<void> initialize(
    String uid, {
    VoidCallback? onNotificationTap,
  }) async {
    _onNotificationTap = onNotificationTap;
    if (_activeUid == uid) return;
    await detach();
    _activeUid = uid;
    const settings = InitializationSettings(
      android: AndroidInitializationSettings('@mipmap/ic_launcher'),
      iOS: DarwinInitializationSettings(
        requestAlertPermission: false,
        requestBadgePermission: false,
        requestSoundPermission: false,
      ),
    );
    await _local.initialize(
      settings: settings,
      onDidReceiveNotificationResponse: (_) => _onNotificationTap?.call(),
    );
    final android = _local
        .resolvePlatformSpecificImplementation<
          AndroidFlutterLocalNotificationsPlugin
        >();
    for (final channel in _channels.values) {
      await android?.createNotificationChannel(channel);
    }
    await _syncDevice(uid);
    // The existing backend sends to FCM tokens rather than installation IDs.
    // ignore: deprecated_member_use
    _tokenSubscription = FirebaseMessaging.instance.onTokenRefresh.listen(
      (token) => _syncDevice(uid, token: token),
    );
    _messageSubscription = FirebaseMessaging.onMessage.listen((message) async {
      final notification = message.notification;
      if (notification == null) return;
      final type =
          message.data['notification_type'] as String? ?? 'announcement';
      final channel = _channels[type] ?? _channels['announcement']!;
      await _local.show(
        id: message.hashCode,
        title: notification.title ?? 'CHENUX TECH',
        body: notification.body,
        notificationDetails: NotificationDetails(
          android: AndroidNotificationDetails(
            channel.id,
            channel.name,
            channelDescription: channel.description,
            importance: channel.importance,
            priority: type == 'breaking'
                ? Priority.high
                : Priority.defaultPriority,
          ),
          iOS: const DarwinNotificationDetails(),
        ),
        payload: message.data['pulse_story_id'] as String?,
      );
    });
    _tapSubscription = FirebaseMessaging.onMessageOpenedApp.listen(
      (_) => _onNotificationTap?.call(),
    );
    final initialMessage = await FirebaseMessaging.instance.getInitialMessage();
    if (initialMessage != null) {
      _onNotificationTap?.call();
    }
  }

  static Future<bool> requestPermission(String uid) async {
    final permission = await FirebaseMessaging.instance.requestPermission(
      alert: true,
      badge: true,
      sound: true,
    );
    final enabled =
        permission.authorizationStatus == AuthorizationStatus.authorized ||
        permission.authorizationStatus == AuthorizationStatus.provisional;
    await _syncDevice(uid, permissionGranted: enabled);
    return enabled;
  }

  static Future<void> syncPreferences(String uid) => _syncDevice(uid);

  static Future<void> detach([String? uid]) async {
    if (uid != null && _activeUid != uid) return;
    await _messageSubscription?.cancel();
    await _tapSubscription?.cancel();
    await _tokenSubscription?.cancel();
    _messageSubscription = null;
    _tapSubscription = null;
    _tokenSubscription = null;
    _activeUid = null;
    _onNotificationTap = null;
  }

  static Future<void> _syncDevice(
    String uid, {
    String? token,
    bool? permissionGranted,
  }) async {
    // ignore: deprecated_member_use
    final fcmToken = token ?? await FirebaseMessaging.instance.getToken();
    if (fcmToken == null || fcmToken.isEmpty) return;
    final settings = await ChenuxServices.firestore
        .collection('users')
        .doc(uid)
        .collection('notification_prefs')
        .doc('settings')
        .get();
    final prefs = settings.data();
    final authorizationStatus =
        (await FirebaseMessaging.instance.getNotificationSettings())
            .authorizationStatus;
    final authorization =
        permissionGranted ??
        (authorizationStatus == AuthorizationStatus.authorized ||
            authorizationStatus == AuthorizationStatus.provisional);
    final enabled = (prefs?['enabled'] as bool? ?? false) && authorization;
    final language = prefs?['preferredLanguage'] as String? ?? 'en';
    final tokenId = sha256.convert(utf8.encode(fcmToken)).toString();
    await ChenuxServices.firestore
        .collection('users')
        .doc(uid)
        .collection('devices')
        .doc(tokenId)
        .set({
          'userId': uid,
          'fcmToken': fcmToken,
          'platform': Platform.isIOS ? 'ios' : 'android',
          'notificationsEnabled': enabled,
          'preferredLanguage': language,
          'updatedAt': FieldValue.serverTimestamp(),
        }, SetOptions(merge: true));
  }
}
