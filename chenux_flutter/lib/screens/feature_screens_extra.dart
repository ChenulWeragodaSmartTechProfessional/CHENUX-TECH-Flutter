import 'dart:async';
import 'dart:math';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:cloud_functions/cloud_functions.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:youtube_player_iframe/youtube_player_iframe.dart';

import '../services/firebase_services.dart';
import '../services/notification_service.dart';
import 'tools_screen.dart';

class FeatureScreen extends StatelessWidget {
  const FeatureScreen({
    super.key,
    required this.name,
    required this.user,
    required this.onBack,
    required this.onOpenNews,
  });

  final String name;
  final User? user;
  final VoidCallback onBack;
  final VoidCallback onOpenNews;

  @override
  Widget build(BuildContext context) {
    if (name == 'tools') {
      return Scaffold(
        appBar: AppBar(
          title: const Text('Tech Tools'),
          leading: IconButton(
            onPressed: onBack,
            icon: const Icon(Icons.arrow_back),
          ),
        ),
        body: const ToolsScreen(),
      );
    }
    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          onPressed: onBack,
          icon: const Icon(Icons.arrow_back),
        ),
        title: Text(switch (name) {
          'pulse' => 'Tech Pulse',
          'videos' => 'CHENUX Videos',
          'competitions' => 'Competitions',
          'admin' => 'Admin Console',
          'bookmarks' => 'Saved items',
          'pulse-preferences' => 'Pulse Preferences',
          _ => 'CHENUX TECH',
        }),
      ),
      body: switch (name) {
        'pulse' => PulseFeature(user: user),
        'videos' => VideosFeature(user: user),
        'competitions' => CompetitionsFeature(user: user),
        'admin' => AdminFeature(user: user),
        'bookmarks' => BookmarksFeature(user: user, onOpenNews: onOpenNews),
        'pulse-preferences' => PulsePreferencesFeature(user: user),
        _ => const Center(child: Text('This section is unavailable.')),
      },
    );
  }
}

class PulseFeature extends StatelessWidget {
  const PulseFeature({super.key, required this.user});

  final User? user;

  @override
  Widget build(BuildContext context) {
    if (user == null) {
      return const Center(
        child: Text('Sign in to sync Tech Pulse stories and preferences.'),
      );
    }
    final storiesQuery = ChenuxServices.firestore
        .collection('pulse_stories')
        .where(
          'status',
          isEqualTo: user!.email?.toLowerCase() == adminEmail
              ? 'pending'
              : 'approved',
        )
        .snapshots();
    return StreamBuilder<QuerySnapshot<Map<String, dynamic>>>(
      stream: storiesQuery,
      builder: (context, snapshot) {
        if (snapshot.hasError) {
          return Center(
            child: Text('Tech Pulse could not load: ${snapshot.error}'),
          );
        }
        if (!snapshot.hasData) {
          return const Center(child: CircularProgressIndicator());
        }
        final stories = snapshot.data!.docs.toList()
          ..sort((a, b) {
            final aDate =
                a.data()['publishedAt'] as Timestamp? ??
                a.data()['createdAt'] as Timestamp?;
            final bDate =
                b.data()['publishedAt'] as Timestamp? ??
                b.data()['createdAt'] as Timestamp?;
            return (bDate?.millisecondsSinceEpoch ?? 0).compareTo(
              aDate?.millisecondsSinceEpoch ?? 0,
            );
          });
        return ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(
              user!.email?.toLowerCase() == adminEmail
                  ? 'Pending editorial review'
                  : 'Official stories from verified technology feeds',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            ...stories.map((story) {
              final data = story.data();
              final title = data['title'] as String? ?? 'Untitled story';
              final summary =
                  data['summaryEn'] as String? ??
                  data['summarySi'] as String? ??
                  '';
              final admin = user!.email?.toLowerCase() == adminEmail;
              return Card(
                margin: const EdgeInsets.symmetric(vertical: 7),
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${data['category'] ?? 'Technology'} • ${data['sourceName'] ?? ''}',
                        style: TextStyle(
                          color: Theme.of(context).colorScheme.primary,
                        ),
                      ),
                      const SizedBox(height: 8),
                      Text(
                        title,
                        style: Theme.of(context).textTheme.titleLarge,
                      ),
                      if (summary.isNotEmpty) ...[
                        const SizedBox(height: 8),
                        Text(summary),
                      ],
                      if (data['sourceUrl'] is String)
                        TextButton.icon(
                          onPressed: () =>
                              _openUrl(context, data['sourceUrl'] as String),
                          icon: const Icon(Icons.open_in_new),
                          label: const Text('Read source'),
                        ),
                      if (!admin)
                        TextButton.icon(
                          onPressed: () => _toggleBookmark(
                            context,
                            user!,
                            story.id,
                            'pulse_story',
                            title,
                            data['category'] as String? ?? 'Technology',
                          ),
                          icon: const Icon(Icons.bookmark_add_outlined),
                          label: const Text('Save story'),
                        ),
                      if (admin)
                        Wrap(
                          spacing: 8,
                          children: [
                            FilledButton(
                              onPressed: () =>
                                  _moderate(context, story.id, 'approved'),
                              child: const Text('Approve'),
                            ),
                            OutlinedButton(
                              onPressed: () =>
                                  _moderate(context, story.id, 'rejected'),
                              child: const Text('Reject'),
                            ),
                          ],
                        ),
                    ],
                  ),
                ),
              );
            }),
            if (stories.isEmpty)
              const Padding(
                padding: EdgeInsets.all(26),
                child: Text('No approved stories are available right now.'),
              ),
            if (user!.email?.toLowerCase() == adminEmail)
              FilledButton.tonal(
                onPressed: () => _run(context, 'triggerPulseCollection'),
                child: const Text('Collect stories from official feeds'),
              ),
            OutlinedButton(
              onPressed: () => Navigator.of(context).push(
                MaterialPageRoute<void>(
                  builder: (_) => Scaffold(
                    appBar: AppBar(title: const Text('Daily Pulse digest')),
                    body: const _DigestList(),
                  ),
                ),
              ),
              child: const Text('View daily digests'),
            ),
            OutlinedButton(
              onPressed: () => Navigator.of(context).push(
                MaterialPageRoute<void>(
                  builder: (_) => Scaffold(
                    appBar: AppBar(
                      title: const Text('Notification preferences'),
                    ),
                    body: PulsePreferencesFeature(user: user),
                  ),
                ),
              ),
              child: const Text('Notification preferences'),
            ),
          ],
        );
      },
    );
  }

  Future<void> _moderate(BuildContext context, String id, String status) async {
    try {
      await ChenuxServices.firestore.collection('pulse_stories').doc(id).update(
        {
          'status': status,
          'updatedAt': FieldValue.serverTimestamp(),
          if (status == 'approved') 'publishedAt': FieldValue.serverTimestamp(),
        },
      );
    } on FirebaseException catch (error) {
      if (context.mounted) {
        _message(context, 'Moderation failed: ${error.message}');
      }
    }
  }
}

class _DigestList extends StatelessWidget {
  const _DigestList();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('pulse_digests')
        .where('published', isEqualTo: true)
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Center(child: Text('Digest load failed: ${snapshot.error}'));
      }
      if (!snapshot.hasData) {
        return const Center(child: CircularProgressIndicator());
      }
      final docs = snapshot.data!.docs.toList()
        ..sort((a, b) {
          final aAt = a.data()['createdAt'] as Timestamp?;
          final bAt = b.data()['createdAt'] as Timestamp?;
          return (bAt?.millisecondsSinceEpoch ?? 0).compareTo(
            aAt?.millisecondsSinceEpoch ?? 0,
          );
        });
      if (docs.isEmpty) {
        return const Center(child: Text('No published digests yet.'));
      }
      return ListView(
        padding: const EdgeInsets.all(16),
        children: docs.map((doc) {
          final data = doc.data();
          return Card(
            child: ListTile(
              title: Text(
                data['headlineEn'] as String? ?? 'CHENUX Daily Pulse',
              ),
              subtitle: Text(data['summaryEn'] as String? ?? ''),
              isThreeLine: true,
            ),
          );
        }).toList(),
      );
    },
  );
}

class VideosFeature extends StatefulWidget {
  const VideosFeature({super.key, required this.user});

  final User? user;

  @override
  State<VideosFeature> createState() => _VideosFeatureState();
}

class _VideosFeatureState extends State<VideosFeature> {
  bool _shorts = false;
  Map<String, dynamic>? _activeVideo;
  YoutubePlayerController? _player;

  @override
  void dispose() {
    _player?.close();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return StreamBuilder(
      stream: ChenuxServices.firestore
          .collection('videos')
          .where('published', isEqualTo: true)
          .snapshots(),
      builder: (context, snapshot) {
        if (snapshot.hasError) {
          return Center(
            child: Text('Videos could not load: ${snapshot.error}'),
          );
        }
        if (!snapshot.hasData) {
          return const Center(child: CircularProgressIndicator());
        }
        final items =
            snapshot.data!.docs
                .map((doc) {
                  return {'id': doc.id, ...doc.data()};
                })
                .where(
                  (item) => (item['shortVideo'] as bool? ?? false) == _shorts,
                )
                .toList()
              ..sort(
                (a, b) => ((b['featuredVideo'] as bool? ?? false) ? 1 : 0)
                    .compareTo((a['featuredVideo'] as bool? ?? false) ? 1 : 0),
              );
        if (_activeVideo != null && _player != null) {
          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Align(
                alignment: Alignment.centerLeft,
                child: TextButton.icon(
                  onPressed: () => setState(() {
                    _activeVideo = null;
                    _player?.close();
                    _player = null;
                  }),
                  icon: const Icon(Icons.arrow_back),
                  label: const Text('All videos'),
                ),
              ),
              YoutubePlayer(controller: _player!, aspectRatio: 16 / 9),
              const SizedBox(height: 12),
              Text(
                _activeVideo!['title'] as String? ?? 'CHENUX TECH Video',
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ],
          );
        }
        return ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Card(
              child: ListTile(
                leading: const Icon(
                  Icons.subscriptions,
                  color: Color(0xffe53935),
                ),
                title: const Text('CHENUX TECH • @chenuxtech'),
                subtitle: const Text('Official channel • Videos & Shorts'),
                trailing: IconButton(
                  tooltip: 'Subscribe',
                  onPressed: () => _openUrl(
                    context,
                    'https://www.youtube.com/@chenuxtech?sub_confirmation=1',
                  ),
                  icon: const Icon(Icons.open_in_new),
                ),
              ),
            ),
            const SizedBox(height: 8),
            SegmentedButton<bool>(
              segments: const [
                ButtonSegment(value: false, label: Text('Videos')),
                ButtonSegment(value: true, label: Text('Shorts')),
              ],
              selected: {_shorts},
              onSelectionChanged: (value) =>
                  setState(() => _shorts = value.first),
            ),
            if (items.isEmpty)
              const Padding(
                padding: EdgeInsets.all(24),
                child: Text('No videos have been published by the admin yet.'),
              ),
            ...items.map((item) {
              final id = item['youtubeId'] as String? ?? '';
              final url = 'https://www.youtube.com/watch?v=$id';
              return Card(
                margin: const EdgeInsets.only(top: 10),
                child: ListTile(
                  leading: const Icon(Icons.play_circle_outline),
                  title: Text(item['title'] as String? ?? 'CHENUX Video'),
                  subtitle: Text(
                    '${item['category'] ?? 'Tutorials'}${(item['durationLabel'] as String? ?? '').isEmpty ? '' : ' • ${item['durationLabel']}'}',
                  ),
                  onTap: () {
                    if (RegExp(r'^[A-Za-z0-9_-]{11}$').hasMatch(id)) {
                      _player?.close();
                      setState(() {
                        _activeVideo = item;
                        _player = YoutubePlayerController.fromVideoId(
                          videoId: id,
                          autoPlay: false,
                          params: const YoutubePlayerParams(
                            showFullscreenButton: true,
                            strictRelatedVideos: true,
                          ),
                        );
                      });
                    } else {
                      _openUrl(context, url);
                    }
                  },
                  trailing: Wrap(
                    children: [
                      if (widget.user != null)
                        IconButton(
                          tooltip: 'Save video',
                          onPressed: () => _toggleBookmark(
                            context,
                            widget.user!,
                            item['id'] as String,
                            'video',
                            item['title'] as String? ?? 'CHENUX Video',
                            item['category'] as String? ?? 'Tutorials',
                          ),
                          icon: const Icon(Icons.bookmark_add_outlined),
                        ),
                      IconButton(
                        tooltip: 'Open on YouTube',
                        onPressed: () => _openUrl(context, url),
                        icon: const Icon(Icons.open_in_new),
                      ),
                    ],
                  ),
                ),
              );
            }),
            OutlinedButton(
              onPressed: () => _openUrl(
                context,
                'https://www.youtube.com/@chenuxtech/videos',
              ),
              child: const Text('Open official YouTube channel'),
            ),
          ],
        );
      },
    );
  }
}

class CompetitionsFeature extends StatelessWidget {
  const CompetitionsFeature({super.key, required this.user});

  final User? user;

  @override
  Widget build(BuildContext context) {
    if (user == null) {
      return const Center(child: Text('Sign in to register for competitions.'));
    }
    return StreamBuilder(
      stream: ChenuxServices.firestore
          .collection('app_config')
          .doc('global')
          .snapshots(),
      builder: (context, configSnapshot) {
        if (configSnapshot.hasError) {
          return Center(
            child: Text(
              'Competition settings could not load: ${configSnapshot.error}',
            ),
          );
        }
        if (configSnapshot.data?.data()?['competitionsEnabled'] == false) {
          return const Center(
            child: Text('Competitions are currently closed.'),
          );
        }
        return StreamBuilder(
          stream: ChenuxServices.firestore
              .collection('competitions')
              .where('published', isEqualTo: true)
              .snapshots(),
          builder: (context, snapshot) {
            if (snapshot.hasError) {
              return Center(
                child: Text('Competitions could not load: ${snapshot.error}'),
              );
            }
            if (!snapshot.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final competitions = snapshot.data!.docs.toList()
              ..sort(
                (a, b) => ((a.data()['roundNumber'] as num?) ?? 0).compareTo(
                  (b.data()['roundNumber'] as num?) ?? 0,
                ),
              );
            return ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Text(
                      'CHENUX 3-Round Championship\nCombined score across Rounds 1–3 determines the winner. The leaderboard and integrity review use actual competition entries.',
                      style: Theme.of(context).textTheme.bodyLarge,
                    ),
                  ),
                ),
                StreamBuilder(
                  stream: ChenuxServices.firestore
                      .collection('competition_entries')
                      .where('userId', isEqualTo: user!.uid)
                      .snapshots(),
                  builder: (context, entrySnapshot) {
                    if (entrySnapshot.hasError) {
                      return Text(
                        'Your entries could not load: ${entrySnapshot.error}',
                      );
                    }
                    final entries = entrySnapshot.data?.docs ?? [];
                    return Text(
                      'Your rounds scored: ${entries.where((doc) => doc.data()['reviewStatus'] != 'disqualified' && ((doc.data()['score'] as num?) ?? 0) > 0).length} / 3',
                    );
                  },
                ),
                if (competitions.isEmpty)
                  const Padding(
                    padding: EdgeInsets.all(24),
                    child: Text('No competitions published yet.'),
                  ),
                ...competitions.map((doc) {
                  final data = doc.data();
                  return Card(
                    margin: const EdgeInsets.symmetric(vertical: 8),
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'ROUND ${data['roundNumber'] ?? 1} • ${(data['status'] as String? ?? 'upcoming').toUpperCase()}',
                          ),
                          const SizedBox(height: 6),
                          Text(
                            data['title'] as String? ?? '',
                            style: Theme.of(context).textTheme.titleLarge,
                          ),
                          const SizedBox(height: 6),
                          Text(data['description'] as String? ?? ''),
                          const SizedBox(height: 8),
                          Text('Prize: ${data['prize'] ?? '—'}'),
                          if (data['winnerName'] is String)
                            Padding(
                              padding: const EdgeInsets.only(top: 8),
                              child: Text(
                                'Winner: ${data['winnerName']} • ${data['winnerScore'] ?? 0} points',
                              ),
                            ),
                          const SizedBox(height: 8),
                          FilledButton(
                            onPressed: () =>
                                _register(context, user!, doc.id, data),
                            child: const Text('Register for round'),
                          ),
                        ],
                      ),
                    ),
                  );
                }),
                const SizedBox(height: 10),
                Text(
                  'Leaderboard',
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                const _Leaderboard(),
                Text(
                  'My competition history',
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                ...competitions.map(
                  (doc) => StreamBuilder(
                    stream: ChenuxServices.firestore
                        .collection('competition_entries')
                        .where('competitionId', isEqualTo: doc.id)
                        .where('userId', isEqualTo: user!.uid)
                        .limit(1)
                        .snapshots(),
                    builder: (context, entrySnapshot) {
                      if (entrySnapshot.hasError) {
                        return Text(
                          'History load failed: ${entrySnapshot.error}',
                        );
                      }
                      if (!entrySnapshot.hasData ||
                          entrySnapshot.data!.docs.isEmpty) {
                        return const SizedBox.shrink();
                      }
                      final result = entrySnapshot.data!.docs.first.data();
                      return ListTile(
                        title: Text(doc.data()['title'] as String? ?? 'Round'),
                        subtitle: Text(
                          'Score: ${result['score'] ?? 0} • ${(result['reviewStatus'] as String? ?? 'clean').toUpperCase()}',
                        ),
                      );
                    },
                  ),
                ),
              ],
            );
          },
        );
      },
    );
  }

  Future<void> _register(
    BuildContext context,
    User user,
    String competitionId,
    Map<String, dynamic> competition,
  ) async {
    final safeId = competitionId.replaceAll(RegExp(r'[^a-zA-Z0-9_-]'), '_');
    final docId = '${user.uid}_$safeId';
    try {
      final ref = ChenuxServices.firestore
          .collection('competition_entries')
          .doc(docId);
      final current = await ref.get();
      if (!context.mounted) return;
      if (current.exists) {
        _message(context, 'You are already registered for this round.');
        return;
      }
      await ref.set({
        'userId': user.uid,
        'displayName': user.displayName ?? 'CHENUX Competitor',
        'competitionId': safeId,
        'roundNumber': ((competition['roundNumber'] as num?) ?? 1)
            .toInt()
            .clamp(1, 3),
        'score': 0,
        'timeTakenSeconds': 0,
        'leaveEventsCount': 0,
        'reviewStatus': 'clean',
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      });
      if (context.mounted) _message(context, 'Registered for this round.');
    } on FirebaseException catch (error) {
      if (context.mounted) {
        _message(context, 'Registration failed: ${error.message}');
      }
    }
  }
}

class _Leaderboard extends StatelessWidget {
  const _Leaderboard();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('competition_entries')
        .where('reviewStatus', whereIn: ['clean', 'approved'])
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Leaderboard unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      final totals = <String, ({String name, int score, int seconds})>{};
      for (final entry in snapshot.data!.docs) {
        final data = entry.data();
        final uid = data['userId'] as String? ?? '';
        if (uid.isEmpty) continue;
        final previous = totals[uid];
        totals[uid] = (
          name:
              previous?.name ?? data['displayName'] as String? ?? 'Competitor',
          score:
              (previous?.score ?? 0) + ((data['score'] as num?)?.toInt() ?? 0),
          seconds:
              (previous?.seconds ?? 0) +
              ((data['timeTakenSeconds'] as num?)?.toInt() ?? 0),
        );
      }
      final rankings = totals.entries.toList()
        ..sort((a, b) {
          final score = b.value.score.compareTo(a.value.score);
          return score != 0
              ? score
              : a.value.seconds.compareTo(b.value.seconds);
        });
      if (rankings.isEmpty) return const Text('No scored entries yet.');
      return Column(
        children: rankings.take(20).toList().asMap().entries.map((ranking) {
          final row = ranking.value;
          return ListTile(
            leading: Text('#${ranking.key + 1}'),
            title: Text(row.value.name),
            subtitle: Text('Combined time: ${row.value.seconds}s'),
            trailing: Text('${row.value.score} pts'),
          );
        }).toList(),
      );
    },
  );
}

class PulsePreferencesFeature extends StatefulWidget {
  const PulsePreferencesFeature({super.key, required this.user});

  final User? user;

  @override
  State<PulsePreferencesFeature> createState() =>
      _PulsePreferencesFeatureState();
}

class _PulsePreferencesFeatureState extends State<PulsePreferencesFeature> {
  static const _categories = [
    'Artificial Intelligence',
    'Smartphones',
    'Computers and Hardware',
    'Space and Astronomy',
    'Gaming',
    'Software',
    'Cybersecurity',
    'Web Development',
    'Scientific Discoveries',
    'International Technology Events',
    'Developer Tools',
  ];
  bool _enabled = false;
  bool _permissionGranted = false;
  bool _quiet = true;
  bool _breakingNews = true;
  bool _dailyDigest = true;
  bool _aiUpdates = true;
  bool _productLaunches = true;
  bool _eventReminders = true;
  int _quietStart = 22;
  int _quietEnd = 7;
  String _frequency = 'realtime';
  String _language = 'en';
  Set<String> _selected = _categories.toSet();
  bool _loaded = false;

  @override
  void initState() {
    super.initState();
    unawaited(_restore());
  }

  Future<void> _restore() async {
    if (widget.user == null) {
      setState(() => _loaded = true);
      return;
    }
    try {
      final doc = await ChenuxServices.firestore
          .collection('users')
          .doc(widget.user!.uid)
          .collection('notification_prefs')
          .doc('settings')
          .get();
      final data = doc.data();
      if (data != null && mounted) {
        setState(() {
          _enabled = data['enabled'] as bool? ?? false;
          _permissionGranted = data['permissionGranted'] as bool? ?? false;
          _quiet = data['quietHoursEnabled'] as bool? ?? true;
          _breakingNews = data['breakingNews'] as bool? ?? true;
          _dailyDigest = data['dailyDigest'] as bool? ?? true;
          _aiUpdates = data['aiUpdates'] as bool? ?? true;
          _productLaunches = data['productLaunches'] as bool? ?? true;
          _eventReminders = data['eventReminders'] as bool? ?? true;
          _quietStart = (data['quietHoursStart'] as num?)?.toInt() ?? 22;
          _quietEnd = (data['quietHoursEnd'] as num?)?.toInt() ?? 7;
          _frequency = data['frequency'] as String? ?? 'realtime';
          _language = data['preferredLanguage'] as String? ?? 'en';
          _selected =
              (data['preferredCategories'] as List<dynamic>? ?? _categories)
                  .whereType<String>()
                  .toSet();
        });
      }
    } on FirebaseException catch (error) {
      if (mounted) {
        _message(context, 'Could not load preferences: ${error.message}');
      }
    } finally {
      if (mounted) setState(() => _loaded = true);
    }
  }

  Future<void> _save() async {
    if (widget.user == null) {
      _message(context, 'Sign in to save notification preferences.');
      return;
    }
    try {
      await ChenuxServices.firestore
          .collection('users')
          .doc(widget.user!.uid)
          .collection('notification_prefs')
          .doc('settings')
          .set({
            'userId': widget.user!.uid,
            'permissionGranted': _permissionGranted,
            'enabled': _enabled,
            'breakingNews': _breakingNews,
            'dailyDigest': _dailyDigest,
            'aiUpdates': _aiUpdates,
            'productLaunches': _productLaunches,
            'eventReminders': _eventReminders,
            'preferredCategories': _selected.toList(),
            'preferredLanguage': _language,
            'frequency': _frequency,
            'quietHoursEnabled': _quiet,
            'quietHoursStart': _quietStart,
            'quietHoursEnd': _quietEnd,
            'updatedAt': FieldValue.serverTimestamp(),
          });
      await NotificationService.syncPreferences(widget.user!.uid);
      if (mounted) _message(context, 'Tech Pulse preferences saved.');
    } on FirebaseException catch (error) {
      if (mounted) {
        _message(context, 'Preference save failed: ${error.message}');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!_loaded) return const Center(child: CircularProgressIndicator());
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        SwitchListTile(
          value: _enabled,
          onChanged: (value) async {
            if (widget.user == null) {
              _message(context, 'Sign in to manage notification preferences.');
              return;
            }
            if (value) {
              try {
                final granted = await NotificationService.requestPermission(
                  widget.user!.uid,
                );
                if (!context.mounted) return;
                setState(() {
                  _permissionGranted = granted;
                  _enabled = granted;
                });
                if (!granted) {
                  _message(
                    context,
                    'Allow notifications in system settings to enable alerts.',
                  );
                  return;
                }
              } on FirebaseException catch (error) {
                if (!context.mounted) return;
                _message(
                  context,
                  'Permission request failed: ${error.message}',
                );
                return;
              }
            } else {
              setState(() => _enabled = false);
            }
            await _save();
          },
          title: const Text('Enable Tech Pulse notifications'),
          subtitle: Text(
            _permissionGranted
                ? 'System permission granted'
                : 'System permission not granted',
          ),
        ),
        SwitchListTile(
          value: _quiet,
          onChanged: (value) => setState(() => _quiet = value),
          title: const Text('Quiet hours'),
          subtitle: Text(
            '${_quietStart.toString().padLeft(2, '0')}:00 – ${_quietEnd.toString().padLeft(2, '0')}:00',
          ),
        ),
        Row(
          children: [
            Expanded(
              child: DropdownButtonFormField<int>(
                key: ValueKey('quiet-start-$_quietStart'),
                initialValue: _quietStart,
                decoration: const InputDecoration(labelText: 'Quiet start'),
                items: List.generate(
                  24,
                  (hour) => DropdownMenuItem(
                    value: hour,
                    child: Text('${hour.toString().padLeft(2, '0')}:00'),
                  ),
                ),
                onChanged: (hour) {
                  if (hour != null) setState(() => _quietStart = hour);
                },
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: DropdownButtonFormField<int>(
                key: ValueKey('quiet-end-$_quietEnd'),
                initialValue: _quietEnd,
                decoration: const InputDecoration(labelText: 'Quiet end'),
                items: List.generate(
                  24,
                  (hour) => DropdownMenuItem(
                    value: hour,
                    child: Text('${hour.toString().padLeft(2, '0')}:00'),
                  ),
                ),
                onChanged: (hour) {
                  if (hour != null) setState(() => _quietEnd = hour);
                },
              ),
            ),
          ],
        ),
        const ListTile(title: Text('Alert types')),
        SwitchListTile(
          value: _breakingNews,
          onChanged: (value) => setState(() => _breakingNews = value),
          title: const Text('Breaking technology news'),
        ),
        SwitchListTile(
          value: _dailyDigest,
          onChanged: (value) => setState(() => _dailyDigest = value),
          title: const Text('Daily technology digest'),
        ),
        SwitchListTile(
          value: _aiUpdates,
          onChanged: (value) => setState(() => _aiUpdates = value),
          title: const Text('AI updates'),
        ),
        SwitchListTile(
          value: _productLaunches,
          onChanged: (value) => setState(() => _productLaunches = value),
          title: const Text('Product launches'),
        ),
        SwitchListTile(
          value: _eventReminders,
          onChanged: (value) => setState(() => _eventReminders = value),
          title: const Text('Event reminders'),
        ),
        const ListTile(title: Text('Delivery frequency')),
        DropdownButtonFormField<String>(
          initialValue: _frequency,
          items: const [
            DropdownMenuItem(value: 'realtime', child: Text('Real-time')),
            DropdownMenuItem(value: 'every_4h', child: Text('Every 4 hours')),
            DropdownMenuItem(value: 'daily', child: Text('Daily digest')),
            DropdownMenuItem(
              value: 'important_only',
              child: Text('Important only'),
            ),
          ],
          onChanged: (value) {
            if (value != null) setState(() => _frequency = value);
          },
        ),
        const ListTile(title: Text('Notification language')),
        SegmentedButton<String>(
          segments: const [
            ButtonSegment(value: 'en', label: Text('English')),
            ButtonSegment(value: 'si', label: Text('සිංහල')),
          ],
          selected: {_language},
          onSelectionChanged: (value) =>
              setState(() => _language = value.first),
        ),
        const ListTile(title: Text('Preferred categories')),
        Wrap(
          spacing: 8,
          children: _categories.map((category) {
            final selected = _selected.contains(category);
            return FilterChip(
              label: Text(category),
              selected: selected,
              onSelected: (value) => setState(() {
                if (value) {
                  _selected.add(category);
                } else {
                  _selected.remove(category);
                }
              }),
            );
          }).toList(),
        ),
        FilledButton(onPressed: _save, child: const Text('Save preferences')),
      ],
    );
  }
}

class BookmarksFeature extends StatelessWidget {
  const BookmarksFeature({
    super.key,
    required this.user,
    required this.onOpenNews,
  });

  final User? user;
  final VoidCallback onOpenNews;

  @override
  Widget build(BuildContext context) {
    if (user == null) {
      return const Center(child: Text('Sign in to sync saved items.'));
    }
    return StreamBuilder(
      stream: ChenuxServices.firestore
          .collection('users')
          .doc(user!.uid)
          .collection('bookmarks')
          .snapshots(),
      builder: (context, snapshot) {
        if (snapshot.hasError) {
          return Center(
            child: Text('Saved items failed to load: ${snapshot.error}'),
          );
        }
        if (!snapshot.hasData) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.data!.docs.isEmpty) {
          return const Center(child: Text('No saved items yet.'));
        }
        return ListView(
          children: snapshot.data!.docs.map((doc) {
            final data = doc.data();
            return ListTile(
              leading: const Icon(Icons.bookmark),
              title: Text(data['title'] as String? ?? ''),
              subtitle: Text(data['subtitle'] as String? ?? ''),
              trailing: IconButton(
                tooltip: 'Remove saved item',
                onPressed: () => doc.reference.delete(),
                icon: const Icon(Icons.delete_outline),
              ),
              onTap: onOpenNews,
            );
          }).toList(),
        );
      },
    );
  }
}

class AdminFeature extends StatefulWidget {
  const AdminFeature({super.key, required this.user});

  final User? user;

  @override
  State<AdminFeature> createState() => _AdminFeatureState();
}

class _AdminFeatureState extends State<AdminFeature> {
  final _title = TextEditingController();
  final _summary = TextEditingController();
  final _content = TextEditingController();
  final _category = TextEditingController(text: 'Technology');
  final _youtube = TextEditingController();
  final _prize = TextEditingController();
  final _roundNumber = TextEditingController(text: '1');
  final _duration = TextEditingController(text: '180');
  final _startsAt = TextEditingController(text: 'Upcoming');
  bool _busy = false;

  bool get _isAdmin => widget.user?.email?.toLowerCase() == adminEmail;

  @override
  void dispose() {
    _title.dispose();
    _summary.dispose();
    _content.dispose();
    _category.dispose();
    _youtube.dispose();
    _prize.dispose();
    _roundNumber.dispose();
    _duration.dispose();
    _startsAt.dispose();
    super.dispose();
  }

  Future<void> _run(
    Future<void> Function() action, [
    String message = 'Changes saved.',
  ]) async {
    setState(() => _busy = true);
    try {
      await action();
      if (mounted) _message(context, message);
    } on FirebaseFunctionsException catch (error) {
      if (mounted) _message(context, 'Cloud Function failed: ${error.message}');
    } on FirebaseException catch (error) {
      if (mounted) _message(context, 'Admin action failed: ${error.message}');
    } on FormatException catch (error) {
      if (mounted) _message(context, error.message);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!_isAdmin) {
      return const Center(child: Text('Admin Console access is restricted.'));
    }
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        const Text(
          'Publishing tools are limited to the configured administrator.',
        ),
        const SizedBox(height: 12),
        const _AdminUsers(),
        const SizedBox(height: 12),
        Text('Publish article', style: Theme.of(context).textTheme.titleLarge),
        TextField(
          controller: _title,
          decoration: const InputDecoration(labelText: 'Title'),
        ),
        TextField(
          controller: _summary,
          decoration: const InputDecoration(labelText: 'Summary'),
        ),
        TextField(
          controller: _category,
          decoration: const InputDecoration(labelText: 'Category'),
        ),
        TextField(
          controller: _content,
          minLines: 5,
          maxLines: 10,
          decoration: const InputDecoration(labelText: 'Markdown content'),
        ),
        FilledButton(
          onPressed: _busy
              ? null
              : () => _run(() async {
                  if (_title.text.trim().isEmpty ||
                      _summary.text.trim().isEmpty ||
                      _content.text.trim().isEmpty) {
                    throw const FormatException(
                      'Enter an article title, summary and full content.',
                    );
                  }
                  const allowedCategories = {
                    'AI',
                    'Smartphones',
                    'Computers',
                    'Software',
                    'Space',
                    'Science',
                    'Technology',
                    'Gaming',
                  };
                  if (_title.text.trim().length > 180 ||
                      _summary.text.trim().length > 400 ||
                      _content.text.trim().length > 10000 ||
                      !allowedCategories.contains(_category.text.trim())) {
                    throw const FormatException(
                      'Article fields exceed Firestore limits or use an unsupported category.',
                    );
                  }
                  await ChenuxServices.firestore.collection('articles').add({
                    'title': _title.text.trim(),
                    'summary': _summary.text.trim(),
                    'content': _content.text.trim(),
                    'category': _category.text.trim(),
                    'authorName': widget.user?.displayName ?? 'CHENUX TECH',
                    'readTimeMinutes': min(
                      60,
                      max(
                        1,
                        (_content.text.trim().split(RegExp(r'\s+')).length /
                                200)
                            .ceil(),
                      ),
                    ),
                    'published': true,
                    'featured': false,
                    'createdAt': FieldValue.serverTimestamp(),
                    'updatedAt': FieldValue.serverTimestamp(),
                  });
                }, 'Article published.'),
          child: const Text('Publish article'),
        ),
        const Divider(height: 34),
        Text(
          'Publish YouTube video',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        TextField(
          controller: _youtube,
          decoration: const InputDecoration(
            labelText: 'Video URL or 11-character ID',
          ),
        ),
        FilledButton(
          onPressed: _busy
              ? null
              : () => _run(() async {
                  if (_title.text.trim().isEmpty) {
                    throw const FormatException('Enter a video title.');
                  }
                  if (_title.text.trim().length > 180 ||
                      _category.text.trim().length > 50) {
                    throw const FormatException(
                      'Video title or category exceeds the allowed length.',
                    );
                  }
                  final id = _extractYoutubeId(_youtube.text);
                  if (id == null) {
                    throw const FormatException(
                      'Enter a valid YouTube video ID or URL.',
                    );
                  }
                  await ChenuxServices.firestore.collection('videos').add({
                    'title': _title.text.trim(),
                    'youtubeId': id,
                    'category': _category.text.trim().isEmpty
                        ? 'Tutorials'
                        : _category.text.trim(),
                    'shortVideo': _youtube.text.contains('/shorts/'),
                    'durationLabel': '',
                    'viewsLabel': '',
                    'published': true,
                    'featuredVideo': false,
                    'sortOrder': 500,
                    'allowEmbed': true,
                    'createdAt': FieldValue.serverTimestamp(),
                    'updatedAt': FieldValue.serverTimestamp(),
                  });
                }, 'Video published.'),
          child: const Text('Publish video'),
        ),
        const SizedBox(height: 12),
        const _AdminVideos(),
        const Divider(height: 34),
        Text(
          'Create competition round',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        TextField(
          controller: _prize,
          decoration: const InputDecoration(labelText: 'Prize'),
        ),
        TextField(
          controller: _roundNumber,
          keyboardType: TextInputType.number,
          decoration: const InputDecoration(labelText: 'Round number (1–3)'),
        ),
        TextField(
          controller: _duration,
          keyboardType: TextInputType.number,
          decoration: const InputDecoration(
            labelText: 'Challenge duration (seconds, 60–3600)',
          ),
        ),
        TextField(
          controller: _startsAt,
          maxLength: 60,
          decoration: const InputDecoration(labelText: 'Starts at label'),
        ),
        FilledButton(
          onPressed: _busy
              ? null
              : () => _run(() async {
                  if (_title.text.trim().isEmpty ||
                      _summary.text.trim().isEmpty ||
                      _prize.text.trim().isEmpty) {
                    throw const FormatException(
                      'Enter a competition title, description and prize.',
                    );
                  }
                  if (_title.text.trim().length > 150 ||
                      _summary.text.trim().length > 1200 ||
                      _prize.text.trim().length > 150 ||
                      _startsAt.text.trim().isEmpty ||
                      _startsAt.text.trim().length > 60) {
                    throw const FormatException(
                      'Competition fields exceed the allowed length.',
                    );
                  }
                  final round = int.tryParse(_roundNumber.text.trim());
                  final duration = int.tryParse(_duration.text.trim());
                  if (round == null ||
                      round < 1 ||
                      round > 3 ||
                      duration == null ||
                      duration < 60 ||
                      duration > 3600) {
                    throw const FormatException(
                      'Round must be 1–3 and duration must be 60–3600 seconds.',
                    );
                  }
                  await ChenuxServices.firestore.collection('competitions').add(
                    {
                      'title': _title.text.trim(),
                      'description': _summary.text.trim(),
                      'prize': _prize.text.trim(),
                      'roundNumber': round,
                      'durationSeconds': duration,
                      'startsAtLabel': _startsAt.text.trim(),
                      'status': 'upcoming',
                      'winnerName': '',
                      'published': true,
                      'createdAt': FieldValue.serverTimestamp(),
                      'updatedAt': FieldValue.serverTimestamp(),
                    },
                  );
                }, 'Competition round published.'),
          child: const Text('Create round'),
        ),
        const SizedBox(height: 12),
        const _AdminCompetitionEntries(),
        const _AdminCompetitionRounds(),
        const Divider(height: 34),
        Text(
          'App configuration',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        _AdminAppConfig(
          onSave: (changes) => _run(() => _saveGlobalConfig(changes)),
        ),
        const Divider(height: 34),
        Text(
          'Tech Pulse operations',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            OutlinedButton(
              onPressed: _busy
                  ? null
                  : () => _run(
                      () =>
                          ChenuxServices.callFunction('triggerPulseCollection'),
                      'Official feeds collected.',
                    ),
              child: const Text('Collect feeds'),
            ),
            OutlinedButton(
              onPressed: _busy
                  ? null
                  : () => _run(
                      () => ChenuxServices.callFunction(
                        'generateDailyPulseDigest',
                      ),
                      'Daily digest generated.',
                    ),
              child: const Text('Generate digest'),
            ),
            OutlinedButton(
              onPressed: _busy
                  ? null
                  : () => _run(
                      () => ChenuxServices.callFunction(
                        'dispatchScheduledPulseNotifications',
                      ),
                      'Scheduled notifications dispatched.',
                    ),
              child: const Text('Dispatch notifications'),
            ),
            OutlinedButton(
              onPressed: _busy
                  ? null
                  : () => _run(
                      () => ChenuxServices.callFunction(
                        'sendManualPulseNotification',
                        {
                          'title': _title.text.trim(),
                          'message': _summary.text.trim(),
                          'category': _category.text.trim(),
                          'notificationType': 'announcement',
                          'targetLanguage': 'all',
                        },
                      ),
                      'Notification sent.',
                    ),
              child: const Text('Send announcement'),
            ),
            OutlinedButton(
              onPressed: _busy
                  ? null
                  : () =>
                        _run(_seedSources, 'Official feed sources are ready.'),
              child: const Text('Seed official RSS sources'),
            ),
          ],
        ),
        const SizedBox(height: 14),
        const _AdminScheduledNotifications(),
        const SizedBox(height: 14),
        const _AdminPulseConfig(),
        const SizedBox(height: 14),
        const _AdminPulseStats(),
        const SizedBox(height: 14),
        const _AdminPulseSources(),
        const SizedBox(height: 14),
        const _AdminPulseQueue(),
      ],
    );
  }

  Future<void> _seedSources() async {
    const sources = <Map<String, String>>[
      {
        'id': 'src_google',
        'name': 'Google Blog',
        'url': 'https://blog.google/rss/',
        'category': 'Software',
      },
      {
        'id': 'src_microsoft',
        'name': 'Microsoft Blog',
        'url': 'https://blogs.microsoft.com/feed/',
        'category': 'Software',
      },
      {
        'id': 'src_apple',
        'name': 'Apple Newsroom',
        'url': 'https://www.apple.com/newsroom/rss-feed.rss',
        'category': 'Smartphones',
      },
      {
        'id': 'src_samsung',
        'name': 'Samsung Newsroom',
        'url': 'https://news.samsung.com/global/feed',
        'category': 'Smartphones',
      },
      {
        'id': 'src_openai',
        'name': 'OpenAI News',
        'url': 'https://openai.com/news/rss.xml',
        'category': 'Artificial Intelligence',
      },
      {
        'id': 'src_nasa',
        'name': 'NASA News',
        'url': 'https://www.nasa.gov/feed/',
        'category': 'Space and Astronomy',
      },
      {
        'id': 'src_esa',
        'name': 'ESA Top News',
        'url': 'https://www.esa.int/rssfeed/TopNews',
        'category': 'Space and Astronomy',
      },
      {
        'id': 'src_nvidia',
        'name': 'NVIDIA Blog',
        'url': 'https://blogs.nvidia.com/feed/',
        'category': 'Computers and Hardware',
      },
      {
        'id': 'src_github',
        'name': 'GitHub Blog',
        'url': 'https://github.blog/feed/',
        'category': 'Developer Tools',
      },
      {
        'id': 'src_android',
        'name': 'Android Developers',
        'url': 'https://android-developers.googleblog.com/atom.xml',
        'category': 'Developer Tools',
      },
      {
        'id': 'src_mozilla',
        'name': 'Mozilla Blog',
        'url': 'https://blog.mozilla.org/feed/',
        'category': 'Web Development',
      },
    ];
    for (final source in sources) {
      await ChenuxServices.firestore
          .collection('pulse_sources')
          .doc(source['id'])
          .set({
            'name': source['name'],
            'feedUrl': source['url'],
            'category': source['category'],
            'enabled': true,
            'official': true,
            'lastFetchStatus': 'idle',
            'consecutiveFailures': 0,
            'lastFetchedLabel': 'Ready to sync',
            'updatedAt': FieldValue.serverTimestamp(),
          }, SetOptions(merge: true));
    }
  }

  Future<void> _saveGlobalConfig(Map<String, Object?> changes) async {
    final ref = ChenuxServices.firestore.collection('app_config').doc('global');
    final snapshot = await ref.get();
    final existing = snapshot.data() ?? const <String, dynamic>{};
    await ref.set({
      'aiEnabled': changes['aiEnabled'] ?? existing['aiEnabled'] ?? true,
      'aiModel':
          changes['aiModel'] ?? existing['aiModel'] ?? 'gemini-2.5-flash',
      'dailyAiLimit': changes['dailyAiLimit'] ?? existing['dailyAiLimit'] ?? 50,
      'competitionsEnabled':
          changes['competitionsEnabled'] ??
          existing['competitionsEnabled'] ??
          true,
      'demoBannerVisible':
          changes['demoBannerVisible'] ??
          existing['demoBannerVisible'] ??
          false,
      'updatedAt': FieldValue.serverTimestamp(),
    }, SetOptions(merge: true));
  }
}

class _AdminAppConfig extends StatelessWidget {
  const _AdminAppConfig({required this.onSave});

  final Future<void> Function(Map<String, Object?> changes) onSave;

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('app_config')
        .doc('global')
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('App configuration unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      final data = snapshot.data!.data() ?? const <String, dynamic>{};
      return _AdminAppConfigForm(
        key: ValueKey(data['updatedAt']?.toString() ?? 'default-config'),
        data: data,
        onSave: onSave,
      );
    },
  );
}

class _AdminAppConfigForm extends StatefulWidget {
  const _AdminAppConfigForm({
    super.key,
    required this.data,
    required this.onSave,
  });

  final Map<String, dynamic> data;
  final Future<void> Function(Map<String, Object?> changes) onSave;

  @override
  State<_AdminAppConfigForm> createState() => _AdminAppConfigFormState();
}

class _AdminAppConfigFormState extends State<_AdminAppConfigForm> {
  late final _model = TextEditingController(
    text: widget.data['aiModel'] as String? ?? 'gemini-2.5-flash',
  );
  late final _dailyLimit = TextEditingController(
    text: '${widget.data['dailyAiLimit'] ?? 50}',
  );
  late bool _aiEnabled = widget.data['aiEnabled'] as bool? ?? true;
  late bool _competitionsEnabled =
      widget.data['competitionsEnabled'] as bool? ?? true;
  late bool _demoBannerVisible =
      widget.data['demoBannerVisible'] as bool? ?? false;
  bool _saving = false;

  @override
  void dispose() {
    _model.dispose();
    _dailyLimit.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final model = _model.text.trim();
    final limit = int.tryParse(_dailyLimit.text.trim());
    if (model.isEmpty ||
        model.length > 80 ||
        limit == null ||
        limit < 1 ||
        limit > 10000) {
      _message(
        context,
        'Use a model label up to 80 characters and a daily limit from 1 to 10000.',
      );
      return;
    }
    setState(() => _saving = true);
    try {
      await widget.onSave({
        'aiEnabled': _aiEnabled,
        'aiModel': model,
        'dailyAiLimit': limit,
        'competitionsEnabled': _competitionsEnabled,
        'demoBannerVisible': _demoBannerVisible,
      });
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'AI and app controls',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _aiEnabled,
            title: const Text('Enable CHENUX AI'),
            onChanged: (value) => setState(() => _aiEnabled = value),
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _competitionsEnabled,
            title: const Text('Enable competitions'),
            onChanged: (value) => setState(() => _competitionsEnabled = value),
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _demoBannerVisible,
            title: const Text('Show demo banner'),
            onChanged: (value) => setState(() => _demoBannerVisible = value),
          ),
          TextField(
            controller: _model,
            maxLength: 80,
            decoration: const InputDecoration(labelText: 'AI model label'),
          ),
          TextField(
            controller: _dailyLimit,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(
              labelText: 'Daily AI usage limit',
            ),
          ),
          const SizedBox(height: 8),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: Text(_saving ? 'Saving…' : 'Save app configuration'),
          ),
        ],
      ),
    ),
  );
}

class _AdminPulseConfig extends StatelessWidget {
  const _AdminPulseConfig();

  static const _categories = [
    'Artificial Intelligence',
    'Smartphones',
    'Computers and Hardware',
    'Space and Astronomy',
    'Gaming',
    'Software',
    'Cybersecurity',
    'Web Development',
    'Scientific Discoveries',
    'International Technology Events',
    'Developer Tools',
  ];

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('pulse_config')
        .doc('global')
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Pulse configuration unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      final config = snapshot.data!.data() ?? const <String, dynamic>{};
      return _AdminPulseConfigForm(
        key: ValueKey(
          config['updatedAt']?.toString() ?? 'default-pulse-config',
        ),
        config: config,
        categories: _categories,
      );
    },
  );
}

class _AdminPulseConfigForm extends StatefulWidget {
  const _AdminPulseConfigForm({
    super.key,
    required this.config,
    required this.categories,
  });

  final Map<String, dynamic> config;
  final List<String> categories;

  @override
  State<_AdminPulseConfigForm> createState() => _AdminPulseConfigFormState();
}

class _AdminPulseConfigFormState extends State<_AdminPulseConfigForm> {
  late final _interval = TextEditingController(
    text: '${widget.config['collectIntervalHours'] ?? 3}',
  );
  late final _maxPerDay = TextEditingController(
    text: '${widget.config['maxNotificationsPerDay'] ?? 6}',
  );
  late final _digestHour = TextEditingController(
    text: '${widget.config['digestHourUtc'] ?? 2}',
  );
  late bool _autoCollect = widget.config['autoCollectEnabled'] as bool? ?? true;
  late bool _autoApprove =
      widget.config['autoApproveStories'] as bool? ?? false;
  late final Set<String> _enabledCategories = Set<String>.from(
    (widget.config['enabledCategories'] as List<dynamic>? ?? widget.categories)
        .whereType<String>(),
  );
  bool _saving = false;

  @override
  void dispose() {
    _interval.dispose();
    _maxPerDay.dispose();
    _digestHour.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final interval = int.tryParse(_interval.text.trim());
    final maxPerDay = int.tryParse(_maxPerDay.text.trim());
    final digestHour = int.tryParse(_digestHour.text.trim());
    if (interval == null ||
        interval < 1 ||
        interval > 24 ||
        maxPerDay == null ||
        maxPerDay < 1 ||
        maxPerDay > 20 ||
        digestHour == null ||
        digestHour < 0 ||
        digestHour > 23 ||
        _enabledCategories.isEmpty) {
      _message(
        context,
        'Set valid collection, notification and digest values, and select at least one category.',
      );
      return;
    }
    setState(() => _saving = true);
    try {
      await ChenuxServices.firestore
          .collection('pulse_config')
          .doc('global')
          .set({
            'autoCollectEnabled': _autoCollect,
            'collectIntervalHours': interval,
            'autoApproveStories': _autoApprove,
            'maxNotificationsPerDay': maxPerDay,
            'enabledCategories': _enabledCategories.toList(),
            'digestHourUtc': digestHour,
            'updatedAt': FieldValue.serverTimestamp(),
          }, SetOptions(merge: true));
      if (mounted) _message(context, 'Pulse configuration saved.');
    } on FirebaseException catch (error) {
      if (mounted) {
        _message(context, 'Pulse configuration failed: ${error.message}');
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Pulse automation and limits',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _autoCollect,
            title: const Text('Automatic feed collection'),
            onChanged: (value) => setState(() => _autoCollect = value),
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _autoApprove,
            title: const Text('Auto-approve official sources'),
            onChanged: (value) => setState(() => _autoApprove = value),
          ),
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _interval,
                  keyboardType: TextInputType.number,
                  decoration: const InputDecoration(
                    labelText: 'Collection interval (hours)',
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: TextField(
                  controller: _maxPerDay,
                  keyboardType: TextInputType.number,
                  decoration: const InputDecoration(
                    labelText: 'Notifications/day',
                  ),
                ),
              ),
            ],
          ),
          TextField(
            controller: _digestHour,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(
              labelText: 'Daily digest hour (UTC, 0–23)',
            ),
          ),
          const SizedBox(height: 10),
          Text(
            'Enabled categories',
            style: Theme.of(context).textTheme.titleSmall,
          ),
          Wrap(
            spacing: 6,
            children: widget.categories.map((category) {
              final selected = _enabledCategories.contains(category);
              return FilterChip(
                label: Text(category),
                selected: selected,
                onSelected: (value) => setState(() {
                  if (value) {
                    _enabledCategories.add(category);
                  } else {
                    _enabledCategories.remove(category);
                  }
                }),
              );
            }).toList(),
          ),
          const SizedBox(height: 8),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: Text(_saving ? 'Saving…' : 'Save Pulse configuration'),
          ),
        ],
      ),
    ),
  );
}

class _AdminPulseStats extends StatelessWidget {
  const _AdminPulseStats();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('pulse_stats')
        .doc('global')
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Pulse statistics unavailable: ${snapshot.error}');
      }
      final stats = snapshot.data?.data();
      if (stats == null) return const SizedBox.shrink();
      return Card(
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Live Pulse statistics',
                style: Theme.of(context).textTheme.titleMedium,
              ),
              Text(
                'Stories: ${stats['pendingStories'] ?? 0} pending • ${stats['approvedStories'] ?? 0} approved • ${stats['rejectedStories'] ?? 0} rejected',
              ),
              Text(
                'Sources: ${stats['activeSources'] ?? 0} enabled • ${stats['disabledSources'] ?? 0} disabled',
              ),
              Text(
                'Notifications: ${stats['notificationsSent'] ?? 0} sent • ${stats['scheduledNotifications'] ?? 0} scheduled',
              ),
              Text(
                'Subscribers: ${stats['subscribersCount'] ?? 0} • Last collection: ${stats['lastCollectedLabel'] ?? 'Not yet run'}',
              ),
            ],
          ),
        ),
      );
    },
  );
}

class _AdminScheduledNotifications extends StatefulWidget {
  const _AdminScheduledNotifications();

  @override
  State<_AdminScheduledNotifications> createState() =>
      _AdminScheduledNotificationsState();
}

class _AdminScheduledNotificationsState
    extends State<_AdminScheduledNotifications> {
  static const _categories = _AdminPulseConfig._categories;
  final _title = TextEditingController();
  final _messageController = TextEditingController();
  String _category = _categories.first;
  String _type = 'announcement';
  String _language = 'all';
  DateTime? _scheduledFor;
  bool _saving = false;

  @override
  void dispose() {
    _title.dispose();
    _messageController.dispose();
    super.dispose();
  }

  Future<void> _chooseDateTime() async {
    final now = DateTime.now();
    final date = await showDatePicker(
      context: context,
      initialDate: _scheduledFor ?? now.add(const Duration(hours: 1)),
      firstDate: DateTime(now.year, now.month, now.day),
      lastDate: DateTime(now.year + 2),
    );
    if (date == null || !mounted) return;
    final time = await showTimePicker(
      context: context,
      initialTime: TimeOfDay.fromDateTime(
        _scheduledFor ?? now.add(const Duration(hours: 1)),
      ),
    );
    if (time == null || !mounted) return;
    setState(
      () => _scheduledFor = DateTime(
        date.year,
        date.month,
        date.day,
        time.hour,
        time.minute,
      ),
    );
  }

  Future<void> _schedule() async {
    final title = _title.text.trim();
    final message = _messageController.text.trim();
    final time = _scheduledFor;
    if (title.isEmpty ||
        title.length > 120 ||
        message.isEmpty ||
        message.length > 500) {
      _message(
        context,
        'Enter a title (up to 120 characters) and message (up to 500 characters).',
      );
      return;
    }
    if (time == null || !time.isAfter(DateTime.now())) {
      _message(context, 'Choose a future date and time for this notification.');
      return;
    }
    setState(() => _saving = true);
    try {
      final ref = ChenuxServices.firestore
          .collection('pulse_scheduled_notifications')
          .doc('scheduled_${DateTime.now().millisecondsSinceEpoch}');
      await ref.set({
        'title': title,
        'message': message,
        'category': _category,
        'notificationType': _type,
        'targetLanguage': _language,
        'storyId': '',
        'status': 'scheduled',
        'scheduledForLabel': time.toLocal().toString().substring(0, 16),
        'scheduledForEpochMs': time.millisecondsSinceEpoch,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      });
      if (!mounted) return;
      _title.clear();
      _messageController.clear();
      setState(() => _scheduledFor = null);
      _message(context, 'Notification scheduled.');
    } on FirebaseException catch (error) {
      if (mounted) _message(context, 'Scheduling failed: ${error.message}');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _sendNow() async {
    final title = _title.text.trim();
    final message = _messageController.text.trim();
    if (title.isEmpty || message.isEmpty) {
      _message(context, 'Enter a title and message first.');
      return;
    }
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Send notification now?'),
        content: const Text(
          'This sends a push notification to matching opted-in subscribers.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Send now'),
          ),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    setState(() => _saving = true);
    try {
      final result = await ChenuxServices.callFunctionMap(
        'sendManualPulseNotification',
        {
          'title': title,
          'message': message,
          'category': _category,
          'notificationType': _type,
          'targetLanguage': _language,
        },
      );
      if (!mounted) return;
      _messageController.clear();
      _title.clear();
      _message(
        context,
        'Notification sent to ${result['sentCount'] ?? 0} devices.',
      );
    } on FirebaseFunctionsException catch (error) {
      if (mounted) {
        _message(context, 'Push send failed: ${error.message ?? error.code}');
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(
        'Schedule and send notifications',
        style: Theme.of(context).textTheme.titleMedium,
      ),
      TextField(
        controller: _title,
        maxLength: 120,
        decoration: const InputDecoration(labelText: 'Notification title'),
      ),
      TextField(
        controller: _messageController,
        maxLength: 500,
        maxLines: 3,
        decoration: const InputDecoration(labelText: 'Message'),
      ),
      DropdownButtonFormField<String>(
        initialValue: _category,
        decoration: const InputDecoration(labelText: 'Category'),
        items: _categories
            .map(
              (category) =>
                  DropdownMenuItem(value: category, child: Text(category)),
            )
            .toList(),
        onChanged: (value) {
          if (value != null) setState(() => _category = value);
        },
      ),
      DropdownButtonFormField<String>(
        initialValue: _type,
        decoration: const InputDecoration(labelText: 'Notification type'),
        items: const [
          DropdownMenuItem(value: 'breaking', child: Text('Breaking')),
          DropdownMenuItem(value: 'digest', child: Text('Digest')),
          DropdownMenuItem(value: 'event', child: Text('Event')),
          DropdownMenuItem(value: 'announcement', child: Text('Announcement')),
        ],
        onChanged: (value) {
          if (value != null) setState(() => _type = value);
        },
      ),
      SegmentedButton<String>(
        segments: const [
          ButtonSegment(value: 'all', label: Text('All languages')),
          ButtonSegment(value: 'en', label: Text('English')),
          ButtonSegment(value: 'si', label: Text('සිංහල')),
        ],
        selected: {_language},
        onSelectionChanged: (values) =>
            setState(() => _language = values.first),
      ),
      OutlinedButton.icon(
        onPressed: _chooseDateTime,
        icon: const Icon(Icons.schedule),
        label: Text(
          _scheduledFor == null
              ? 'Choose schedule time'
              : _scheduledFor!.toLocal().toString().substring(0, 16),
        ),
      ),
      Wrap(
        spacing: 8,
        children: [
          FilledButton(
            onPressed: _saving ? null : _schedule,
            child: const Text('Schedule notification'),
          ),
          OutlinedButton(
            onPressed: _saving ? null : _sendNow,
            child: const Text('Send immediately'),
          ),
        ],
      ),
      StreamBuilder(
        stream: ChenuxServices.firestore
            .collection('pulse_scheduled_notifications')
            .orderBy('scheduledForEpochMs', descending: true)
            .limit(30)
            .snapshots(),
        builder: (context, snapshot) {
          if (snapshot.hasError) {
            return Text(
              'Scheduled notifications unavailable: ${snapshot.error}',
            );
          }
          if (!snapshot.hasData) return const LinearProgressIndicator();
          return Column(
            children: snapshot.data!.docs.map((notification) {
              final data = notification.data();
              final status = data['status'] as String? ?? 'scheduled';
              return ListTile(
                title: Text(data['title'] as String? ?? ''),
                subtitle: Text(
                  '${data['scheduledForLabel'] ?? ''} • ${data['targetLanguage'] ?? 'all'} • ${status.toUpperCase()}',
                ),
                trailing: status == 'scheduled'
                    ? IconButton(
                        tooltip: 'Cancel scheduled notification',
                        onPressed: () async {
                          try {
                            await notification.reference.update({
                              'status': 'cancelled',
                              'updatedAt': FieldValue.serverTimestamp(),
                            });
                          } on FirebaseException catch (error) {
                            if (context.mounted) {
                              _message(
                                context,
                                'Could not cancel notification: ${error.message}',
                              );
                            }
                          }
                        },
                        icon: const Icon(Icons.cancel_outlined),
                      )
                    : null,
              );
            }).toList(),
          );
        },
      ),
    ],
  );
}

class _AdminUsers extends StatefulWidget {
  const _AdminUsers();

  @override
  State<_AdminUsers> createState() => _AdminUsersState();
}

class _AdminUsersState extends State<_AdminUsers> {
  final _search = TextEditingController();
  final List<_ManagedUser> _users = [];
  String? _nextPageToken;
  String? _error;
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    unawaited(_loadUsers());
  }

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  Future<void> _loadUsers({bool append = false}) async {
    if (_loading) return;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final response = await ChenuxServices.callFunctionMap(
        'listManagedUsers',
        {
          'maxResults': 50,
          if (append && _nextPageToken != null) 'pageToken': _nextPageToken!,
        },
      );
      final records = response['users'];
      if (records is! List) {
        throw const FormatException('The user list response is malformed.');
      }
      final page = records
          .whereType<Map>()
          .map(
            (record) => _ManagedUser.fromMap(Map<String, dynamic>.from(record)),
          )
          .toList();
      if (!mounted) return;
      setState(() {
        if (append) {
          _users.addAll(page);
        } else {
          _users
            ..clear()
            ..addAll(page);
        }
        _nextPageToken = response['nextPageToken'] as String?;
      });
    } on FirebaseFunctionsException catch (error) {
      if (mounted) setState(() => _error = error.message ?? error.code);
    } on FirebaseException catch (error) {
      if (mounted) setState(() => _error = error.message ?? error.code);
    } on FormatException catch (error) {
      if (mounted) setState(() => _error = error.message);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _editUser(_ManagedUser user) async {
    final name = TextEditingController(text: user.displayName);
    var language = user.preferredLanguage;
    var darkTheme = user.darkTheme;
    var notificationsEnabled = user.notificationsEnabled;
    var disabled = user.disabled;
    final result = await showDialog<Map<String, Object?>>(
      context: context,
      builder: (context) => StatefulBuilder(
        builder: (context, setDialogState) => AlertDialog(
          title: const Text('Manage account'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(user.email.isEmpty ? user.uid : user.email),
                const SizedBox(height: 12),
                TextField(
                  controller: name,
                  maxLength: 60,
                  decoration: const InputDecoration(labelText: 'Display name'),
                ),
                DropdownButtonFormField<String>(
                  initialValue: language,
                  decoration: const InputDecoration(labelText: 'Language'),
                  items: const [
                    DropdownMenuItem(value: 'en', child: Text('English')),
                    DropdownMenuItem(value: 'si', child: Text('සිංහල')),
                  ],
                  onChanged: (value) {
                    if (value != null) {
                      setDialogState(() => language = value);
                    }
                  },
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Dark theme'),
                  value: darkTheme,
                  onChanged: (value) => setDialogState(() => darkTheme = value),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Pulse notifications'),
                  value: notificationsEnabled,
                  onChanged: (value) =>
                      setDialogState(() => notificationsEnabled = value),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Disable sign-in'),
                  subtitle: const Text(
                    'Disabled users cannot sign in until re-enabled.',
                  ),
                  value: disabled,
                  onChanged: (value) => setDialogState(() => disabled = value),
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, {
                'displayName': name.text.trim(),
                'preferredLanguage': language,
                'darkTheme': darkTheme,
                'notificationsEnabled': notificationsEnabled,
                'disabled': disabled,
              }),
              child: const Text('Save account'),
            ),
          ],
        ),
      ),
    );
    name.dispose();
    if (result == null || !mounted) return;
    try {
      await ChenuxServices.callFunctionMap('manageUserAccount', {
        'uid': user.uid,
        ...result,
      });
      if (!mounted) return;
      setState(() {
        final index = _users.indexWhere((record) => record.uid == user.uid);
        if (index >= 0) {
          _users[index] = user.copyWith(
            displayName: result['displayName']! as String,
            preferredLanguage: result['preferredLanguage']! as String,
            darkTheme: result['darkTheme']! as bool,
            notificationsEnabled: result['notificationsEnabled']! as bool,
            disabled: result['disabled']! as bool,
          );
        }
      });
      _message(context, 'Account settings updated.');
    } on FirebaseFunctionsException catch (error) {
      if (mounted) {
        _message(
          context,
          'Account update failed: ${error.message ?? error.code}',
        );
      }
    } on FirebaseException catch (error) {
      if (mounted) {
        _message(
          context,
          'Account update failed: ${error.message ?? error.code}',
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final query = _search.text.trim().toLowerCase();
    final visible = _users.where((user) {
      return query.isEmpty ||
          user.email.toLowerCase().contains(query) ||
          user.displayName.toLowerCase().contains(query) ||
          user.uid.toLowerCase().contains(query);
    });
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(
                  child: Text(
                    'User accounts (${_users.length}${_nextPageToken == null ? '' : '+'})',
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                ),
                IconButton(
                  tooltip: 'Refresh account list',
                  onPressed: _loading ? null : () => _loadUsers(),
                  icon: const Icon(Icons.refresh),
                ),
              ],
            ),
            TextField(
              controller: _search,
              onChanged: (_) => setState(() {}),
              decoration: const InputDecoration(
                labelText: 'Search name, email or user ID',
                prefixIcon: Icon(Icons.search),
              ),
            ),
            if (_loading) const LinearProgressIndicator(),
            if (_error != null)
              ListTile(
                title: Text('Could not load accounts: $_error'),
                trailing: TextButton(
                  onPressed: _loading ? null : () => _loadUsers(),
                  child: const Text('Retry'),
                ),
              ),
            if (!_loading && _error == null && _users.isEmpty)
              const Padding(
                padding: EdgeInsets.all(12),
                child: Text('No Firebase Authentication accounts found.'),
              ),
            ...visible.map(
              (user) => ListTile(
                contentPadding: EdgeInsets.zero,
                leading: CircleAvatar(
                  child: Text(
                    user.displayName.isEmpty
                        ? '?'
                        : user.displayName.characters.first.toUpperCase(),
                  ),
                ),
                title: Text(user.displayName),
                subtitle: Text(
                  '${user.email.isEmpty ? user.uid : user.email}\n'
                  'Score ${user.totalScore} • ${user.preferredLanguage.toUpperCase()} • '
                  '${user.disabled ? 'DISABLED' : 'ACTIVE'}',
                ),
                isThreeLine: true,
                trailing: IconButton(
                  tooltip: 'Manage account',
                  onPressed: () => _editUser(user),
                  icon: const Icon(Icons.manage_accounts_outlined),
                ),
              ),
            ),
            if (_nextPageToken != null)
              OutlinedButton.icon(
                onPressed: _loading ? null : () => _loadUsers(append: true),
                icon: const Icon(Icons.expand_more),
                label: const Text('Load next 50 accounts'),
              ),
          ],
        ),
      ),
    );
  }
}

class _ManagedUser {
  const _ManagedUser({
    required this.uid,
    required this.email,
    required this.displayName,
    required this.disabled,
    required this.preferredLanguage,
    required this.darkTheme,
    required this.notificationsEnabled,
    required this.totalScore,
  });

  final String uid;
  final String email;
  final String displayName;
  final bool disabled;
  final String preferredLanguage;
  final bool darkTheme;
  final bool notificationsEnabled;
  final num totalScore;

  factory _ManagedUser.fromMap(Map<String, dynamic> data) {
    final profile = Map<String, dynamic>.from(
      data['profile'] as Map? ?? const {},
    );
    return _ManagedUser(
      uid: data['uid'] as String? ?? '',
      email: data['email'] as String? ?? '',
      displayName: data['displayName'] as String? ?? 'CHENUX Member',
      disabled: data['disabled'] as bool? ?? false,
      preferredLanguage: profile['preferredLanguage'] as String? ?? 'en',
      darkTheme: profile['darkTheme'] as bool? ?? true,
      notificationsEnabled: profile['notificationsEnabled'] as bool? ?? true,
      totalScore: profile['totalScore'] as num? ?? 0,
    );
  }

  _ManagedUser copyWith({
    String? displayName,
    bool? disabled,
    String? preferredLanguage,
    bool? darkTheme,
    bool? notificationsEnabled,
  }) => _ManagedUser(
    uid: uid,
    email: email,
    displayName: displayName ?? this.displayName,
    disabled: disabled ?? this.disabled,
    preferredLanguage: preferredLanguage ?? this.preferredLanguage,
    darkTheme: darkTheme ?? this.darkTheme,
    notificationsEnabled: notificationsEnabled ?? this.notificationsEnabled,
    totalScore: totalScore,
  );
}

class _AdminVideos extends StatelessWidget {
  const _AdminVideos();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore.collection('videos').snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Video management unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      final videos = snapshot.data!.docs.toList()
        ..sort(
          (a, b) => ((a.data()['sortOrder'] as num?) ?? 0).compareTo(
            (b.data()['sortOrder'] as num?) ?? 0,
          ),
        );
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('Manage videos', style: Theme.of(context).textTheme.titleMedium),
          ...videos.map(
            (video) => ListTile(
              title: Text(video.data()['title'] as String? ?? 'Untitled video'),
              subtitle: Text(
                '${video.data()['published'] == false ? 'Unpublished' : 'Published'}${video.data()['featuredVideo'] == true ? ' • Featured' : ''}',
              ),
              trailing: PopupMenuButton<String>(
                onSelected: (action) =>
                    _manageVideo(context, video, videos, action),
                itemBuilder: (_) => const [
                  PopupMenuItem(value: 'edit', child: Text('Edit video')),
                  PopupMenuItem(
                    value: 'feature',
                    child: Text('Toggle featured'),
                  ),
                  PopupMenuItem(value: 'up', child: Text('Move earlier')),
                  PopupMenuItem(value: 'down', child: Text('Move later')),
                  PopupMenuItem(
                    value: 'publish',
                    child: Text('Toggle publish'),
                  ),
                  PopupMenuItem(value: 'delete', child: Text('Delete')),
                ],
              ),
            ),
          ),
        ],
      );
    },
  );

  Future<void> _manageVideo(
    BuildContext context,
    QueryDocumentSnapshot<Map<String, dynamic>> video,
    List<QueryDocumentSnapshot<Map<String, dynamic>>> videos,
    String action,
  ) async {
    try {
      final data = video.data();
      if (action == 'edit') {
        final titleController = TextEditingController(
          text: data['title'] as String? ?? '',
        );
        final idController = TextEditingController(
          text: data['youtubeId'] as String? ?? '',
        );
        final categoryController = TextEditingController(
          text: data['category'] as String? ?? 'Tutorials',
        );
        final durationController = TextEditingController(
          text: data['durationLabel'] as String? ?? '',
        );
        final viewsController = TextEditingController(
          text: data['viewsLabel'] as String? ?? '',
        );
        final orderController = TextEditingController(
          text: '${data['sortOrder'] ?? 500}',
        );
        var shortVideo = data['shortVideo'] as bool? ?? false;
        var featured = data['featuredVideo'] as bool? ?? false;
        var allowEmbed = data['allowEmbed'] as bool? ?? true;
        final changes = await showDialog<Map<String, Object?>>(
          context: context,
          builder: (context) => StatefulBuilder(
            builder: (context, setDialogState) => AlertDialog(
              title: const Text('Edit video'),
              content: SingleChildScrollView(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    TextField(
                      controller: titleController,
                      maxLength: 180,
                      decoration: const InputDecoration(labelText: 'Title'),
                    ),
                    TextField(
                      controller: idController,
                      decoration: const InputDecoration(
                        labelText: 'YouTube URL or video ID',
                      ),
                    ),
                    TextField(
                      controller: categoryController,
                      maxLength: 50,
                      decoration: const InputDecoration(labelText: 'Category'),
                    ),
                    TextField(
                      controller: durationController,
                      maxLength: 20,
                      decoration: const InputDecoration(
                        labelText: 'Duration label',
                      ),
                    ),
                    TextField(
                      controller: viewsController,
                      maxLength: 30,
                      decoration: const InputDecoration(
                        labelText: 'Views label',
                      ),
                    ),
                    TextField(
                      controller: orderController,
                      keyboardType: TextInputType.number,
                      decoration: const InputDecoration(
                        labelText: 'Sort order (0–1000)',
                      ),
                    ),
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: const Text('Short'),
                      value: shortVideo,
                      onChanged: (value) =>
                          setDialogState(() => shortVideo = value),
                    ),
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: const Text('Featured'),
                      value: featured,
                      onChanged: (value) =>
                          setDialogState(() => featured = value),
                    ),
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: const Text('Allow embedded playback'),
                      value: allowEmbed,
                      onChanged: (value) =>
                          setDialogState(() => allowEmbed = value),
                    ),
                  ],
                ),
              ),
              actions: [
                TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: const Text('Cancel'),
                ),
                FilledButton(
                  onPressed: () => Navigator.pop(context, {
                    'title': titleController.text.trim(),
                    'youtubeId': _extractYoutubeId(idController.text) ?? '',
                    'category': categoryController.text.trim(),
                    'durationLabel': durationController.text.trim(),
                    'viewsLabel': viewsController.text.trim(),
                    'sortOrder':
                        int.tryParse(orderController.text.trim()) ?? -1,
                    'shortVideo': shortVideo,
                    'featuredVideo': featured,
                    'allowEmbed': allowEmbed,
                  }),
                  child: const Text('Save'),
                ),
              ],
            ),
          ),
        );
        titleController.dispose();
        idController.dispose();
        categoryController.dispose();
        durationController.dispose();
        viewsController.dispose();
        orderController.dispose();
        if (changes == null) return;
        final title = changes['title']! as String;
        final youtubeId = changes['youtubeId']! as String;
        final category = changes['category']! as String;
        final duration = changes['durationLabel']! as String;
        final views = changes['viewsLabel']! as String;
        final order = changes['sortOrder']! as int;
        if (title.isEmpty ||
            title.length > 180 ||
            youtubeId.isEmpty ||
            category.isEmpty ||
            category.length > 50 ||
            duration.length > 20 ||
            views.length > 30 ||
            order < 0 ||
            order > 1000) {
          throw const FormatException(
            'Check video title, YouTube ID, category and sort order.',
          );
        }
        await video.reference.update({
          'title': title,
          'youtubeId': youtubeId,
          'category': category,
          'durationLabel': duration,
          'viewsLabel': views,
          'sortOrder': order,
          'shortVideo': changes['shortVideo'],
          'featuredVideo': changes['featuredVideo'],
          'allowEmbed': changes['allowEmbed'],
          'updatedAt': FieldValue.serverTimestamp(),
        });
      } else if (action == 'feature') {
        await video.reference.update({
          'featuredVideo': !(data['featuredVideo'] as bool? ?? false),
          'updatedAt': FieldValue.serverTimestamp(),
        });
      } else if (action == 'up' || action == 'down') {
        final index = videos.indexWhere((item) => item.id == video.id);
        final targetIndex = index + (action == 'up' ? -1 : 1);
        if (index < 0 || targetIndex < 0 || targetIndex >= videos.length) {
          return;
        }
        final currentOrder = (data['sortOrder'] as num?)?.toInt() ?? index;
        final targetData = videos[targetIndex].data();
        final targetOrder =
            (targetData['sortOrder'] as num?)?.toInt() ?? targetIndex;
        final batch = ChenuxServices.firestore.batch();
        batch.update(video.reference, {'sortOrder': targetOrder});
        batch.update(videos[targetIndex].reference, {
          'sortOrder': currentOrder,
        });
        await batch.commit();
      } else if (action == 'publish') {
        await video.reference.update({
          'published': !(data['published'] as bool? ?? true),
          'updatedAt': FieldValue.serverTimestamp(),
        });
      } else if (action == 'delete') {
        final confirmed = await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: const Text('Delete video?'),
            content: Text(data['title'] as String? ?? 'This video'),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Cancel'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('Delete'),
              ),
            ],
          ),
        );
        if (confirmed != true) return;
        await video.reference.delete();
      }
      if (context.mounted) _message(context, 'Video updated.');
    } on FirebaseException catch (error) {
      if (context.mounted) {
        _message(context, 'Video update failed: ${error.message}');
      }
    } on FormatException catch (error) {
      if (context.mounted) _message(context, error.message);
    }
  }
}

class _AdminCompetitionEntries extends StatelessWidget {
  const _AdminCompetitionEntries();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore
        .collection('competition_entries')
        .limit(100)
        .snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Competition reviews unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Competition entry review',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          ...snapshot.data!.docs.map((entry) {
            final data = entry.data();
            final status = data['reviewStatus'] as String? ?? 'clean';
            return ListTile(
              title: Text(
                data['displayName'] as String? ?? 'Competition entry',
              ),
              subtitle: Text(
                'Score: ${data['score'] ?? 0} • ${status.toUpperCase()}',
              ),
              trailing: PopupMenuButton<String>(
                onSelected: (value) async {
                  try {
                    await entry.reference.update({
                      'reviewStatus': value,
                      'reviewedAt': FieldValue.serverTimestamp(),
                    });
                    if (context.mounted) {
                      _message(context, 'Entry review saved.');
                    }
                  } on FirebaseException catch (error) {
                    if (context.mounted) {
                      _message(
                        context,
                        'Entry review failed: ${error.message}',
                      );
                    }
                  }
                },
                itemBuilder: (_) => const [
                  PopupMenuItem(value: 'clean', child: Text('Mark clean')),
                  PopupMenuItem(value: 'flagged', child: Text('Flag entry')),
                  PopupMenuItem(
                    value: 'disqualified',
                    child: Text('Disqualify'),
                  ),
                ],
              ),
            );
          }),
        ],
      );
    },
  );
}

class _AdminCompetitionRounds extends StatelessWidget {
  const _AdminCompetitionRounds();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore.collection('competitions').snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Competition rounds unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Competition winner announcements',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          ...snapshot.data!.docs.map(
            (round) => ListTile(
              title: Text(round.data()['title'] as String? ?? 'Competition'),
              subtitle: Text(
                round.data()['winnerName'] as String? ?? 'No winner announced',
              ),
              trailing: Wrap(
                children: [
                  IconButton(
                    tooltip: 'Announce highest-scoring eligible entry',
                    onPressed: () => _announceWinner(context, round),
                    icon: const Icon(Icons.emoji_events_outlined),
                  ),
                  IconButton(
                    tooltip: 'Set winner name manually',
                    onPressed: () => _setWinnerName(context, round),
                    icon: const Icon(Icons.edit_outlined),
                  ),
                ],
              ),
            ),
          ),
        ],
      );
    },
  );

  Future<void> _announceWinner(
    BuildContext context,
    QueryDocumentSnapshot<Map<String, dynamic>> round,
  ) async {
    try {
      final entries = await ChenuxServices.firestore
          .collection('competition_entries')
          .where('competitionId', isEqualTo: round.id)
          .get();
      final eligible =
          entries.docs.where((entry) {
            final data = entry.data();
            return data['reviewStatus'] != 'disqualified' &&
                ((data['score'] as num?) ?? 0) > 0;
          }).toList()..sort((a, b) {
            final aData = a.data();
            final bData = b.data();
            final score = ((bData['score'] as num?) ?? 0).compareTo(
              (aData['score'] as num?) ?? 0,
            );
            if (score != 0) return score;
            return ((aData['timeTakenSeconds'] as num?) ?? 0).compareTo(
              (bData['timeTakenSeconds'] as num?) ?? 0,
            );
          });
      if (eligible.isEmpty) {
        if (context.mounted) _message(context, 'No eligible scored entries.');
        return;
      }
      final winner = eligible.first.data();
      await round.reference.update({
        'winnerName': winner['displayName'] ?? 'CHENUX Competitor',
        'updatedAt': FieldValue.serverTimestamp(),
      });
      if (context.mounted) _message(context, 'Winner announced.');
    } on FirebaseException catch (error) {
      if (context.mounted) {
        _message(context, 'Winner announcement failed: ${error.message}');
      }
    }
  }

  Future<void> _setWinnerName(
    BuildContext context,
    QueryDocumentSnapshot<Map<String, dynamic>> round,
  ) async {
    final controller = TextEditingController(
      text: round.data()['winnerName'] as String? ?? '',
    );
    final name = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Announce competition winner'),
        content: TextField(
          controller: controller,
          maxLength: 80,
          decoration: const InputDecoration(labelText: 'Winner display name'),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, controller.text.trim()),
            child: const Text('Announce'),
          ),
        ],
      ),
    );
    controller.dispose();
    if (name == null || !context.mounted) return;
    if (name.isEmpty || name.length > 80) {
      _message(context, 'Enter a winner name up to 80 characters.');
      return;
    }
    try {
      await round.reference.update({
        'winnerName': name,
        'updatedAt': FieldValue.serverTimestamp(),
      });
      if (context.mounted) _message(context, 'Winner announced.');
    } on FirebaseException catch (error) {
      if (context.mounted) {
        _message(context, 'Winner announcement failed: ${error.message}');
      }
    }
  }
}

class _AdminPulseSources extends StatelessWidget {
  const _AdminPulseSources();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore.collection('pulse_sources').snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Pulse sources unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Pulse feed sources',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          const _AddPulseSourceForm(),
          ...snapshot.data!.docs.map((source) {
            final data = source.data();
            final failures =
                (data['consecutiveFailures'] as num?)?.toInt() ?? 0;
            return ListTile(
              title: Text(data['name'] as String? ?? source.id),
              subtitle: Text(
                '${data['feedUrl'] ?? ''}\n'
                '${data['category'] ?? 'Software'} • '
                '${data['lastFetchStatus'] ?? 'Not synced'} • failures: $failures',
              ),
              isThreeLine: true,
              trailing: Wrap(
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  if (failures > 0)
                    IconButton(
                      tooltip: 'Reset failures and re-enable source',
                      onPressed: () async {
                        try {
                          await source.reference.update({
                            'enabled': true,
                            'consecutiveFailures': 0,
                            'lastFetchStatus': 'idle',
                            'lastFetchedLabel': 'Ready to retry',
                            'updatedAt': FieldValue.serverTimestamp(),
                          });
                        } on FirebaseException catch (error) {
                          if (context.mounted) {
                            _message(
                              context,
                              'Source reset failed: ${error.message}',
                            );
                          }
                        }
                      },
                      icon: const Icon(Icons.restart_alt),
                    ),
                  Switch(
                    value: data['enabled'] as bool? ?? false,
                    onChanged: (enabled) async {
                      try {
                        await source.reference.update({
                          'enabled': enabled,
                          'updatedAt': FieldValue.serverTimestamp(),
                        });
                      } on FirebaseException catch (error) {
                        if (context.mounted) {
                          _message(
                            context,
                            'Source update failed: ${error.message}',
                          );
                        }
                      }
                    },
                  ),
                ],
              ),
            );
          }),
        ],
      );
    },
  );
}

class _AddPulseSourceForm extends StatefulWidget {
  const _AddPulseSourceForm();

  @override
  State<_AddPulseSourceForm> createState() => _AddPulseSourceFormState();
}

class _AddPulseSourceFormState extends State<_AddPulseSourceForm> {
  final _name = TextEditingController();
  final _url = TextEditingController();
  final _category = TextEditingController(text: 'Software');
  bool _saving = false;

  @override
  void dispose() {
    _name.dispose();
    _url.dispose();
    _category.dispose();
    super.dispose();
  }

  Future<void> _add() async {
    final name = _name.text.trim();
    final urlText = _url.text.trim();
    final category = _category.text.trim();
    final url = Uri.tryParse(urlText);
    if (name.isEmpty ||
        name.length > 100 ||
        url == null ||
        url.scheme != 'https' ||
        url.host.isEmpty ||
        urlText.length > 600 ||
        !_AdminPulseConfig._categories.contains(category)) {
      _message(
        context,
        'Enter a source name, valid HTTPS RSS URL and supported category.',
      );
      return;
    }
    setState(() => _saving = true);
    try {
      await ChenuxServices.firestore.collection('pulse_sources').add({
        'name': name,
        'feedUrl': urlText,
        'category': category,
        'enabled': true,
        'official': false,
        'lastFetchStatus': 'idle',
        'consecutiveFailures': 0,
        'lastFetchedLabel': 'Never',
        'updatedAt': FieldValue.serverTimestamp(),
      });
      if (!mounted) return;
      _name.clear();
      _url.clear();
      _message(context, 'Pulse source added.');
    } on FirebaseException catch (error) {
      if (mounted) _message(context, 'Could not add source: ${error.message}');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) => Card(
    child: Padding(
      padding: const EdgeInsets.all(12),
      child: Column(
        children: [
          TextField(
            controller: _name,
            maxLength: 100,
            decoration: const InputDecoration(labelText: 'Custom source name'),
          ),
          TextField(
            controller: _url,
            keyboardType: TextInputType.url,
            decoration: const InputDecoration(
              labelText: 'HTTPS RSS/Atom feed URL',
            ),
          ),
          DropdownButtonFormField<String>(
            initialValue: _AdminPulseConfig._categories.contains(_category.text)
                ? _category.text
                : 'Software',
            decoration: const InputDecoration(labelText: 'Category'),
            items: _AdminPulseConfig._categories
                .map(
                  (category) =>
                      DropdownMenuItem(value: category, child: Text(category)),
                )
                .toList(),
            onChanged: (value) {
              if (value != null) _category.text = value;
            },
          ),
          Align(
            alignment: Alignment.centerRight,
            child: FilledButton(
              onPressed: _saving ? null : _add,
              child: const Text('Add feed source'),
            ),
          ),
        ],
      ),
    ),
  );
}

class _AdminPulseQueue extends StatelessWidget {
  const _AdminPulseQueue();

  @override
  Widget build(BuildContext context) => StreamBuilder(
    stream: ChenuxServices.firestore.collection('pulse_stories').snapshots(),
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return Text('Pulse moderation queue unavailable: ${snapshot.error}');
      }
      if (!snapshot.hasData) return const LinearProgressIndicator();
      final docs = snapshot.data!.docs.toList()
        ..sort((a, b) {
          final status = (a.data()['status'] as String? ?? '').compareTo(
            b.data()['status'] as String? ?? '',
          );
          if (status != 0) return status;
          final aAt = a.data()['publishedAt'] as Timestamp?;
          final bAt = b.data()['publishedAt'] as Timestamp?;
          return (bAt?.millisecondsSinceEpoch ?? 0).compareTo(
            aAt?.millisecondsSinceEpoch ?? 0,
          );
        });
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Pulse editorial queue (${docs.length})',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          ...docs.map(
            (doc) => ListTile(
              title: Text(doc.data()['title'] as String? ?? ''),
              subtitle: Text(
                '${doc.data()['sourceName'] ?? ''} • '
                '${doc.data()['category'] ?? 'Technology'} • '
                '${(doc.data()['status'] as String? ?? 'pending').toUpperCase()}'
                '${doc.data()['breaking'] == true ? ' • BREAKING' : ''}',
              ),
              trailing: PopupMenuButton<String>(
                onSelected: (action) async {
                  try {
                    final data = doc.data();
                    if (action == 'delete') {
                      final confirmed = await showDialog<bool>(
                        context: context,
                        builder: (context) => AlertDialog(
                          title: const Text('Delete Pulse story?'),
                          content: Text(data['title'] as String? ?? ''),
                          actions: [
                            TextButton(
                              onPressed: () => Navigator.pop(context, false),
                              child: const Text('Cancel'),
                            ),
                            FilledButton(
                              onPressed: () => Navigator.pop(context, true),
                              child: const Text('Delete'),
                            ),
                          ],
                        ),
                      );
                      if (confirmed != true) return;
                      await doc.reference.delete();
                    } else if (action == 'breaking') {
                      await doc.reference.update({
                        'breaking': !(data['breaking'] as bool? ?? false),
                        'updatedAt': FieldValue.serverTimestamp(),
                      });
                    } else {
                      await doc.reference.update({
                        'status': action,
                        'updatedAt': FieldValue.serverTimestamp(),
                        if (action == 'approved')
                          'publishedAt': FieldValue.serverTimestamp(),
                      });
                    }
                  } on FirebaseException catch (error) {
                    if (context.mounted) {
                      _message(context, 'Moderation failed: ${error.message}');
                    }
                  }
                },
                itemBuilder: (_) => [
                  const PopupMenuItem(
                    value: 'approved',
                    child: Text('Approve'),
                  ),
                  const PopupMenuItem(value: 'rejected', child: Text('Reject')),
                  PopupMenuItem(
                    value: 'breaking',
                    child: Text(
                      doc.data()['breaking'] == true
                          ? 'Remove breaking flag'
                          : 'Mark as breaking',
                    ),
                  ),
                  const PopupMenuItem(
                    value: 'delete',
                    child: Text('Delete story'),
                  ),
                ],
              ),
            ),
          ),
        ],
      );
    },
  );
}

String? _extractYoutubeId(String input) {
  final match = RegExp(
    r'(?:v=|youtu\.be/|shorts/|embed/|live/)([A-Za-z0-9_-]{11})',
  ).firstMatch(input.trim());
  if (match != null) return match.group(1);
  return RegExp(r'^[A-Za-z0-9_-]{11}$').hasMatch(input.trim())
      ? input.trim()
      : null;
}

Future<void> _openUrl(BuildContext context, String input) async {
  final uri = Uri.tryParse(input);
  if (uri == null || !await launchUrl(uri)) {
    if (context.mounted) _message(context, 'Could not open that link.');
  }
}

Future<void> _run(BuildContext context, String function) async {
  try {
    await ChenuxServices.callFunction(function);
  } on FirebaseFunctionsException catch (error) {
    if (context.mounted) {
      _message(context, 'Pulse operation failed: ${error.message}');
    }
  }
}

void _message(BuildContext context, String message) {
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
}

Future<void> _toggleBookmark(
  BuildContext context,
  User user,
  String id,
  String type,
  String title,
  String subtitle,
) async {
  try {
    await ChenuxServices.toggleBookmark(
      user: user,
      id: id,
      type: type,
      title: title,
      subtitle: subtitle,
    );
    if (context.mounted) _message(context, 'Saved items updated.');
  } on FirebaseException catch (error) {
    if (context.mounted) {
      _message(context, 'Bookmark failed: ${error.message}');
    }
  }
}
