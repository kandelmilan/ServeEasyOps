import '../domain/service.dart';
import '../domain/service_repository.dart';
import 'service_api.dart';

class RemoteServiceRepository implements ServiceRepository {
  const RemoteServiceRepository(this._api);

  final ServiceApi _api;

  @override
  Future<ServicePage> list({required String query, required int page}) async {
    final result = await _api.list(query, page);
    return ServicePage(
      items: result.items.map((item) => item.toEntity()).toList(),
      page: result.page,
      totalPages: result.totalPages,
    );
  }

  @override
  Future<Service> get(String id) async => (await _api.get(id)).toEntity();

  @override
  Future<Service> create({
    required String name,
    required String description,
    required double price,
  }) async => (await _api.create({
    'name': name,
    'description': description,
    'price': price,
  })).toEntity();

  @override
  Future<Service> update(
    String id, {
    required String name,
    required String description,
    required double price,
  }) async => (await _api.update(id, {
    'name': name,
    'description': description,
    'price': price,
  })).toEntity();

  @override
  Future<Service> setActive(String id, bool active) async =>
      (await _api.setActive(id, active)).toEntity();
}
