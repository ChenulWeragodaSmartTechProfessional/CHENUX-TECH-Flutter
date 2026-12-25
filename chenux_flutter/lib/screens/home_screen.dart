import 'dart:async';

import 'package:firebase_auth/firebase_auth.dart';
import 'package:material_ui/material_ui.dart';

import '../models/article.dart';
import '../services/firebase_services.dart';
import '../services/notification_service.dart';
import 'feature_screens.dart';
import 'feature_screens_extra.dart';
import 'tools_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({
    super.key,
    required this.user,
    required this.language,
    required this.onLanguageChanged,
    required this.onThemeChanged,
    required this.isDark,
    this.firebaseSetupError,
    this.appCheckError,
  });

  final User? user;
  final String language;
  final ValueChanged<String> onLanguageChanged;
  final ValueChanged<bool> onThemeChanged;
  final bool isDark;
  final String? firebaseSetupError;
  final String? appCheckError;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tab = 0;
  String? _feature;
  late Future<List<Article>> _articles;

  @override
  void initState() {
    super.initState();
    _articles = ChenuxServices.loadLocalArticles();
    if (widget.user != null) {
      unawaited(_restoreProfilePreferences());
      _loadRemote();
      NotificationService.initialize(
        widget.user!.uid,
        onNotificationTap: _openPulse,
      ).catchError((Object error) {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text('Notifications unavailable: $error')),
          );
        }
      });
    }
  }

  void _openPulse() {
    if (!mounted) return;
    setState(() {
      _tab = 0;
      _feature = 'pulse';
    });
  }

  @override
  void dispose() {
    unawaited(NotificationService.detach(widget.user?.uid));
    super.dispose();
  }

  Future<void> _restoreProfilePreferences() async {
    try {
      final profile = await ChenuxServices.firestore
          .collection('users')
          .doc(widget.user!.uid)
          .get();
      if (!mounted) return;
      final data = profile.data();
      final language = data?['preferredLanguage'] as String?;
      if (language == 'en' || language == 'si') {
        widget.onLanguageChanged(language!);
      }
      final isDark = data?['darkTheme'] as bool?;
      if (isDark != null && isDark != widget.isDark) {
        widget.onThemeChanged(isDark);
      }
    } on FirebaseException catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Profile preferences unavailable: ${error.message}'),
          ),
        );
      }
    }
  }

  void _loadRemote() {
    ChenuxServices.loadArticles()
        .then((items) {
          if (mounted) setState(() => _articles = Future.value(items));
        })
        .catchError((Object error) {
          if (mounted) {
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(content: Text('Online article sync failed: $error')),
            );
          }
        });
  }

  @override
  Widget build(BuildContext context) {
    if (_feature != null) {
      return FeatureScreen(
        name: _feature!,
        user: widget.user,
        onBack: () => setState(() => _feature = null),
        onOpenNews: () => setState(() {
          _feature = null;
          _tab = 1;
        }),
      );
    }
    final pages = [
      _LandingTab(
        user: widget.user,
        language: widget.language,
        articles: _articles,
        onNavigate: (feature) => setState(() => _feature = feature),
        onOpenNews: () => setState(() => _tab = 1),
        onOpenArticle: (article) => Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => ArticlePage(
              article: article,
              user: widget.user,
              language: widget.language,
            ),
          ),
        ),
      ),
      NewsTab(
        user: widget.user,
        articles: _articles,
        language: widget.language,
      ),
      AiTab(user: widget.user, language: widget.language),
      const ToolsScreen(),
      ProfileTab(
        user: widget.user,
        language: widget.language,
        isDark: widget.isDark,
        onLanguageChanged: widget.onLanguageChanged,
        onThemeChanged: widget.onThemeChanged,
        onOpenFeature: (feature) => setState(() => _feature = feature),
      ),
    ];
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            if (widget.firebaseSetupError != null)
              MaterialBanner(
                backgroundColor: Theme.of(context).colorScheme.errorContainer,
                content: Text(
                  'Firebase is not configured. Offline content works; sign-in, sync, AI and notifications need Firebase setup. ${widget.firebaseSetupError}',
                  style: TextStyle(
                    color: Theme.of(context).colorScheme.onErrorContainer,
                  ),
                ),
                actions: const [SizedBox.shrink()],
              ),
            if (widget.appCheckError != null)
              MaterialBanner(
                backgroundColor: Theme.of(context).colorScheme.errorContainer,
                content: Text(
                  'Firebase App Check could not start: ${widget.appCheckError}. AI and protected Firebase services may be unavailable.',
                  style: TextStyle(
                    color: Theme.of(context).colorScheme.onErrorContainer,
                  ),
                ),
                actions: const [SizedBox.shrink()],
              ),
            Expanded(
              child: IndexedStack(index: _tab, children: pages),
            ),
          ],
        ),
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tab,
        onDestinationSelected: (index) => setState(() => _tab = index),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.home_outlined),
            selectedIcon: Icon(Icons.home_rounded),
            label: 'Home',
          ),
          NavigationDestination(
            icon: Icon(Icons.newspaper_outlined),
            selectedIcon: Icon(Icons.newspaper_rounded),
            label: 'News',
          ),
          NavigationDestination(
            icon: Icon(Icons.auto_awesome_outlined),
            selectedIcon: Icon(Icons.auto_awesome),
            label: 'CHENUX AI',
          ),
          NavigationDestination(
            icon: Icon(Icons.handyman_outlined),
            selectedIcon: Icon(Icons.handyman),
            label: 'Tools',
          ),
          NavigationDestination(
            icon: Icon(Icons.person_outline),
            selectedIcon: Icon(Icons.person),
            label: 'Profile',
          ),
        ],
      ),
    );
  }
}

class _LandingTab extends StatelessWidget {
  const _LandingTab({
    required this.user,
    required this.language,
    required this.articles,
    required this.onNavigate,
    required this.onOpenNews,
    required this.onOpenArticle,
  });

  final User? user;
  final String language;
  final Future<List<Article>> articles;
  final ValueChanged<String> onNavigate;
  final VoidCallback onOpenNews;
  final ValueChanged<Article> onOpenArticle;

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.fromLTRB(18, 12, 18, 28),
      children: [
        Row(
          children: [
            Image.asset(
              'assets/images/ic_chenux_mark.png',
              width: 42,
              height: 42,
              errorBuilder: (_, _, _) =>
                  const Icon(Icons.bolt, color: Color(0xff12d7ec), size: 38),
            ),
            const SizedBox(width: 10),
            const Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'CHENUX TECH',
                  style: TextStyle(
                    fontWeight: FontWeight.w800,
                    letterSpacing: 1.1,
                  ),
                ),
                Text('Technology • AI • Community'),
              ],
            ),
            const Spacer(),
            IconButton(
              onPressed: () => onNavigate('pulse'),
              tooltip: 'Tech Pulse',
              icon: const Icon(Icons.notifications_active_outlined),
            ),
          ],
        ),
        const SizedBox(height: 14),
        ClipRRect(
          borderRadius: BorderRadius.circular(22),
          child: Image.asset(
            'assets/images/chenux_banner.png',
            height: 176,
            fit: BoxFit.cover,
            errorBuilder: (_, _, _) => Container(
              height: 176,
              alignment: Alignment.centerLeft,
              padding: const EdgeInsets.all(24),
              decoration: const BoxDecoration(
                gradient: LinearGradient(
                  colors: [Color(0xff102340), Color(0xff07596a)],
                ),
              ),
              child: const Text(
                'Build. Learn. Discover.',
                style: TextStyle(
                  fontSize: 28,
                  fontWeight: FontWeight.w800,
                  color: Colors.white,
                ),
              ),
            ),
          ),
        ),
        const SizedBox(height: 18),
        Text(
          user == null
              ? (language == 'si'
                    ? 'තාක්ෂණය ඔබේ භාෂාවෙන්'
                    : 'Technology, made accessible')
              : 'Welcome, ${user!.displayName ?? 'CHENUX Member'}',
          style: Theme.of(context).textTheme.headlineSmall?.copyWith(
            color: Theme.of(context).colorScheme.onSurface,
            fontWeight: FontWeight.w800,
          ),
        ),
        const SizedBox(height: 6),
        Text(
          'Bilingual AI • Sinhala technology guides • 13 offline-ready tools',
          style: TextStyle(
            color: Theme.of(context).colorScheme.onSurfaceVariant,
          ),
        ),
        const SizedBox(height: 18),
        Wrap(
          spacing: 10,
          runSpacing: 10,
          children: [
            _QuickAction(
              label: 'Tech Pulse',
              icon: Icons.bolt,
              onTap: () => onNavigate('pulse'),
            ),
            _QuickAction(
              label: 'Videos',
              icon: Icons.play_circle_outline,
              onTap: () => onNavigate('videos'),
            ),
            _QuickAction(
              label: 'Competitions',
              icon: Icons.emoji_events_outlined,
              onTap: () => onNavigate('competitions'),
            ),
            _QuickAction(
              label: 'Builder tools',
              icon: Icons.handyman_outlined,
              onTap: () => onNavigate('tools'),
            ),
          ],
        ),
        const SizedBox(height: 24),
        Row(
          children: [
            Expanded(
              child: Text(
                'Original CHENUX guides',
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ),
            TextButton(onPressed: onOpenNews, child: const Text('All news')),
          ],
        ),
        FutureBuilder<List<Article>>(
          future: articles,
          builder: (context, snapshot) {
            if (snapshot.hasError) {
              return Text('Could not load articles: ${snapshot.error}');
            }
            if (!snapshot.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            return Column(
              children: snapshot.data!
                  .take(3)
                  .map(
                    (article) => ArticleCard(
                      article: article,
                      onTap: () => onOpenArticle(article),
                    ),
                  )
                  .toList(),
            );
          },
        ),
      ],
    );
  }
}

class _QuickAction extends StatelessWidget {
  const _QuickAction({
    required this.label,
    required this.icon,
    required this.onTap,
  });

  final String label;
  final IconData icon;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => ActionChip(
    avatar: Icon(icon, size: 18),
    label: Text(label),
    onPressed: onTap,
    backgroundColor: Theme.of(context).colorScheme.surface,
    side: BorderSide(color: Theme.of(context).colorScheme.outlineVariant),
  );
}

class ArticleCard extends StatelessWidget {
  const ArticleCard({super.key, required this.article, required this.onTap});

  final Article article;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Card(
      margin: const EdgeInsets.only(bottom: 12),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (article.cover.isNotEmpty)
              Image.asset(
                'assets/images/${article.cover}',
                height: 150,
                width: double.infinity,
                fit: BoxFit.cover,
                errorBuilder: (_, _, _) => const SizedBox.shrink(),
              ),
            Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    '${article.category}  •  ${article.readTimeMinutes} min read',
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.primary,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Text(
                    article.title,
                    style: Theme.of(context).textTheme.titleLarge?.copyWith(
                      color: Theme.of(context).colorScheme.onSurface,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Text(
                    article.summary,
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.onSurfaceVariant,
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
