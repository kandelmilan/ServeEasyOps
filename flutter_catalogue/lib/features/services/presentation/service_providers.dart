import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/native_bridge.dart';
import '../data/remote_service_repository.dart';
import '../data/service_api.dart';
import '../domain/service.dart';
import '../domain/service_repository.dart';

class SessionController extends Notifier<CatalogueSession?> {
  @override
  CatalogueSession? build() => null;

  void set(CatalogueSession? session) => state = session;
}

final sessionProvider = NotifierProvider<SessionController, CatalogueSession?>(
  SessionController.new,
);
final bridgeProvider = Provider<NativeBridge>((ref) => NativeBridge());

final serviceRepositoryProvider = Provider<ServiceRepository>((ref) {
  final session = ref.watch(sessionProvider);
  if (session == null) throw StateError('Sign in to view services.');
  return RemoteServiceRepository(
    ServiceApi(session, () {
      ref.read(sessionProvider.notifier).set(null);
      ref.read(bridgeProvider).unauthorized();
    }),
  );
});


final servicesProvider = FutureProvider.family<ServicePage, (String, int)>(
  (ref, search) => ref
      .watch(serviceRepositoryProvider)
      .list(query: search.$1, page: search.$2),
);

final serviceProvider = FutureProvider.family<Service, String>(
  (ref, id) => ref.watch(serviceRepositoryProvider).get(id),
);
