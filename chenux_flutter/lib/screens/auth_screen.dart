import 'package:material_ui/material_ui.dart';

import '../services/firebase_services.dart';

class AuthScreen extends StatefulWidget {
  const AuthScreen({super.key, required this.onContinueOffline});

  final VoidCallback onContinueOffline;

  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  final _email = TextEditingController();
  final _password = TextEditingController();
  final _name = TextEditingController();
  bool _createAccount = false;
  bool _busy = false;
  String? _error;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    _name.dispose();
    super.dispose();
  }

  Future<void> _run(Future<void> Function() action) async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await action();
    } on Exception catch (error) {
      if (mounted) setState(() => _error = error.toString());
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 480),
            child: ListView(
              padding: const EdgeInsets.all(24),
              shrinkWrap: true,
              children: [
                Image.asset(
                  'assets/images/chenux_logo.png',
                  height: 128,
                  fit: BoxFit.contain,
                  errorBuilder: (context, error, stackTrace) => const Icon(
                    Icons.bolt_rounded,
                    color: Color(0xff12d7ec),
                    size: 78,
                  ),
                ),
                const SizedBox(height: 12),
                Text(
                  'CHENUX TECH',
                  textAlign: TextAlign.center,
                  style: Theme.of(context).textTheme.headlineMedium?.copyWith(
                    fontWeight: FontWeight.w800,
                    letterSpacing: 1.6,
                  ),
                ),
                const SizedBox(height: 8),
                const Text(
                  'Bilingual AI • Tech Pulse • Sinhala guides • 13 builder tools',
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: 30),
                if (_createAccount)
                  TextField(
                    controller: _name,
                    textCapitalization: TextCapitalization.words,
                    decoration: const InputDecoration(labelText: 'Name'),
                  ),
                const SizedBox(height: 10),
                TextField(
                  controller: _email,
                  keyboardType: TextInputType.emailAddress,
                  decoration: const InputDecoration(labelText: 'Email'),
                ),
                const SizedBox(height: 10),
                TextField(
                  controller: _password,
                  obscureText: true,
                  decoration: const InputDecoration(labelText: 'Password'),
                ),
                if (_error != null) ...[
                  const SizedBox(height: 12),
                  Text(
                    _error!,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                ],
                const SizedBox(height: 18),
                FilledButton(
                  onPressed: _busy
                      ? null
                      : () => _run(
                          _createAccount
                              ? () => ChenuxServices.createAccount(
                                  _email.text.trim(),
                                  _password.text,
                                  _name.text.trim(),
                                )
                              : () => ChenuxServices.signInWithEmail(
                                  _email.text.trim(),
                                  _password.text,
                                ),
                        ),
                  child: Text(
                    _createAccount ? 'Create account' : 'Sign in with email',
                  ),
                ),
                const SizedBox(height: 8),
                OutlinedButton.icon(
                  onPressed: _busy
                      ? null
                      : () => _run(ChenuxServices.signInWithGoogle),
                  icon: const Icon(Icons.account_circle_outlined),
                  label: const Text('Continue with Google'),
                ),
                TextButton(
                  onPressed: () =>
                      setState(() => _createAccount = !_createAccount),
                  child: Text(
                    _createAccount
                        ? 'Already have an account? Sign in'
                        : 'New here? Create an account',
                  ),
                ),
                const Divider(height: 32),
                OutlinedButton(
                  onPressed: widget.onContinueOffline,
                  child: const Text('Explore offline content'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
