import 'package:firebase_app_check/firebase_app_check.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

import 'app.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  String? firebaseSetupError;
  String? appCheckError;
  try {
    await Firebase.initializeApp();
  } on FirebaseException catch (error) {
    firebaseSetupError = error.message ?? error.code;
  } on PlatformException catch (error) {
    firebaseSetupError = error.message ?? error.code;
  } on MissingPluginException catch (error) {
    firebaseSetupError = error.message;
  }
  if (firebaseSetupError == null) {
    try {
      await FirebaseAppCheck.instance.activate(
        providerAndroid: kDebugMode
            ? const AndroidDebugProvider()
            : const AndroidPlayIntegrityProvider(),
        providerApple: kDebugMode
            ? const AppleDebugProvider()
            : const AppleDeviceCheckProvider(),
      );
    } on FirebaseException catch (error) {
      appCheckError = error.message ?? error.code;
    } on PlatformException catch (error) {
      appCheckError = error.message ?? error.code;
    }
  }
  runApp(
    ChenuxApp(
      firebaseSetupError: firebaseSetupError,
      appCheckError: appCheckError,
    ),
  );
}
