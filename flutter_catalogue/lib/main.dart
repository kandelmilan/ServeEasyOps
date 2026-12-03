import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/native_bridge.dart';
import 'core/app_style.dart';
import 'features/services/presentation/catalogue_screen.dart';
import 'features/services/presentation/service_providers.dart';

void main() => runApp(const ProviderScope(child: CatalogueApp()));

class CatalogueApp extends ConsumerStatefulWidget {
  const CatalogueApp({super.key});

  @override
  ConsumerState<CatalogueApp> createState() => _CatalogueAppState();
}

class _CatalogueAppState extends ConsumerState<CatalogueApp> {
  bool loading = true;

  @override
  void initState() {
    super.initState();
    NativeBridge.channel.setMethodCallHandler((call) async {
      if (call.method == 'sessionChanged') {
        final data = call.arguments as Map<dynamic, dynamic>?;
        if (data == null) {
          ref.read(sessionProvider.notifier).set(null);
          await SystemNavigator.pop();
          return;
        }
        ref.read(sessionProvider.notifier).set(CatalogueSession.fromMap(data));
      }
    });
    loadSession();
  }

  Future<void> loadSession() async {
    final session = await ref.read(bridgeProvider).getSession();
    if (!mounted) return;
    ref.read(sessionProvider.notifier).set(session);
    setState(() => loading = false);
  }

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider);
    return MaterialApp(
      title: 'ServeEasy Services',
      debugShowCheckedModeBanner: false,
      theme: catalogueTheme(Brightness.light),
      darkTheme: catalogueTheme(Brightness.dark),
      home: loading
          ? const Scaffold(body: Center(child: CircularProgressIndicator()))
          : session == null
          ? const StandaloneLoginScreen()
          : const CatalogueScreen(),
    );
  }
}

class StandaloneLoginScreen extends ConsumerStatefulWidget {
  const StandaloneLoginScreen({super.key});

  @override
  ConsumerState<StandaloneLoginScreen> createState() =>
      _StandaloneLoginScreenState();
}

class _StandaloneLoginScreenState extends ConsumerState<StandaloneLoginScreen> {
  final formKey = GlobalKey<FormState>();
  final server = TextEditingController(
    text: const String.fromEnvironment(
      'API_URL',
      defaultValue: 'http://10.0.2.2:3000/',
    ),
  );
  final email = TextEditingController(text: 'admin@serveeasy.test');
  final password = TextEditingController();
  bool loading = false;
  String? error;

  @override
  void dispose() {
    server.dispose();
    email.dispose();
    password.dispose();
    super.dispose();
  }

  Future<void> login() async {
    if (!formKey.currentState!.validate() || loading) return;
    setState(() {
      loading = true;
      error = null;
    });
    try {
      final baseUrl = server.text.trim().replaceAll(RegExp(r'/*$'), '/');
      final response = await Dio(BaseOptions(baseUrl: baseUrl))
          .post<Map<String, dynamic>>(
            'auth/login',
            data: {'email': email.text.trim(), 'password': password.text},
          );
      final data = response.data!;
      final role = (data['user'] as Map<String, dynamic>)['role'] as String;
      ref
          .read(sessionProvider.notifier)
          .set(
            CatalogueSession(
              token: data['token'] as String,
              baseUrl: baseUrl,
              role: role,
            ),
          );
    } on DioException catch (failure) {
      setState(
        () => error = failure.response?.statusCode == 401
            ? 'Check your email and password.'
            : 'Cannot reach the server. Check its address and network.',
      );
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Service catalogue sign in')),
    body: AppBackground(
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 440),
          child: Form(
            key: formKey,
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Text(
                  'Welcome back',
                  style: Theme.of(context).textTheme.headlineMedium,
                ),
                const SizedBox(height: 8),
                Text(
                  'Sign in to the local API for standalone development.',
                  style: Theme.of(context).textTheme.bodyMedium,
                ),
                const SizedBox(height: 24),
                TextFormField(
                  controller: server,
                  decoration: const InputDecoration(labelText: 'Server URL'),
                  keyboardType: TextInputType.url,
                  validator: (value) =>
                      Uri.tryParse(value ?? '')?.hasScheme == true
                      ? null
                      : 'Enter a full server URL',
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: email,
                  decoration: const InputDecoration(labelText: 'Email'),
                  keyboardType: TextInputType.emailAddress,
                  validator: (value) => value == null || !value.contains('@')
                      ? 'Enter an email'
                      : null,
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: password,
                  decoration: const InputDecoration(labelText: 'Password'),
                  obscureText: true,
                  validator: (value) => value == null || value.isEmpty
                      ? 'Enter a password'
                      : null,
                ),
                if (error != null)
                  Padding(
                    padding: const EdgeInsets.only(top: 12),
                    child: Text(
                      error!,
                      style: TextStyle(
                        color: Theme.of(context).colorScheme.error,
                      ),
                    ),
                  ),
                const SizedBox(height: 24),
                FilledButton(
                  onPressed: loading ? null : login,
                  child: Text(loading ? 'Signing in…' : 'Sign in'),
                ),
              ],
            ),
          ),
        ),
      ),
    ),
  );
}
