import 'package:firebase_auth/firebase_auth.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'screens/auth_screen.dart';
import 'screens/home_screen.dart';
import 'services/firebase_services.dart';

class ChenuxApp extends StatefulWidget {
  const ChenuxApp({super.key, this.firebaseSetupError, this.appCheckError});

  final String? firebaseSetupError;
  final String? appCheckError;

  @override
  State<ChenuxApp> createState() => _ChenuxAppState();
}

class _ChenuxAppState extends State<ChenuxApp> {
  ThemeMode _themeMode = ThemeMode.dark;
  String _language = 'en';
  bool _offlineMode = false;

  @override
  void initState() {
    super.initState();
    _restoreLocalPreferences();
  }

  Future<void> _restoreLocalPreferences() async {
    final preferences = await SharedPreferences.getInstance();
    if (!mounted) return;
    setState(() {
      _themeMode = preferences.getBool('dark_theme') == false
          ? ThemeMode.light
          : ThemeMode.dark;
      _language = preferences.getString('language_code') ?? 'en';
    });
  }

  Future<void> _setTheme(bool isDark) async {
    setState(() => _themeMode = isDark ? ThemeMode.dark : ThemeMode.light);
    final preferences = await SharedPreferences.getInstance();
    await preferences.setBool('dark_theme', isDark);
  }

  Future<void> _setLanguage(String language) async {
    setState(() => _language = language);
    final preferences = await SharedPreferences.getInstance();
    await preferences.setString('language_code', language);
  }

  @override
  Widget build(BuildContext context) {
    final dark = ThemeData(
      brightness: Brightness.dark,
      useMaterial3: true,
      scaffoldBackgroundColor: const Color(0xff080d18),
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xff12d7ec),
        brightness: Brightness.dark,
        surface: const Color(0xff101a2b),
        onSurface: const Color(0xfff3f6fc),
      ),
      fontFamily: 'SpaceGrotesk',
      fontFamilyFallback: const ['NotoSansSinhala'],
      cardTheme: const CardThemeData(
        color: Color(0xff101a2b),
        margin: EdgeInsets.zero,
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: const Color(0xff101a2b),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.all(Radius.circular(14)),
          borderSide: BorderSide(color: Color(0xff344258)),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.all(Radius.circular(14)),
          borderSide: BorderSide(color: Color(0xff344258)),
        ),
      ),
    );
    final light = ThemeData(
      brightness: Brightness.light,
      useMaterial3: true,
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xff007e91),
        brightness: Brightness.light,
        onSurface: const Color(0xff121a28),
      ),
      fontFamily: 'SpaceGrotesk',
      fontFamilyFallback: const ['NotoSansSinhala'],
    );
    return MaterialApp(
      title: 'CHENUX TECH',
      debugShowCheckedModeBanner: false,
      theme: light,
      darkTheme: dark,
      themeMode: _themeMode,
      home: widget.firebaseSetupError == null && !_offlineMode
          ? StreamBuilder<User?>(
              stream: ChenuxServices.auth.authStateChanges(),
              builder: (context, snapshot) {
                if (snapshot.connectionState == ConnectionState.waiting) {
                  return const _LaunchScreen();
                }
                final user = snapshot.data;
                if (user == null) {
                  return AuthScreen(
                    onContinueOffline: () =>
                        setState(() => _offlineMode = true),
                  );
                }
                return HomeScreen(
                  user: user,
                  language: _language,
                  appCheckError: widget.appCheckError,
                  onLanguageChanged: _setLanguage,
                  onThemeChanged: _setTheme,
                  isDark: _themeMode != ThemeMode.light,
                );
              },
            )
          : HomeScreen(
              user: null,
              language: _language,
              firebaseSetupError: widget.firebaseSetupError,
              appCheckError: widget.appCheckError,
              onLanguageChanged: _setLanguage,
              onThemeChanged: _setTheme,
              isDark: _themeMode != ThemeMode.light,
            ),
    );
  }
}

class _LaunchScreen extends StatelessWidget {
  const _LaunchScreen();

  @override
  Widget build(BuildContext context) => const Scaffold(
    body: Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.bolt_rounded, size: 52, color: Color(0xff12d7ec)),
          SizedBox(height: 12),
          Text('CHENUX TECH'),
          SizedBox(height: 20),
          CircularProgressIndicator(),
        ],
      ),
    ),
  );
}
