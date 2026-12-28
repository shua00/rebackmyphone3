"""Test-only Path fixtures; production enumeration continues to exclude loopback."""
import socket, uuid
from lan_p2p_network_paths import IPv4InterfacePath, IngressPath

def make_test_loopback_path():
    try:
        interface_name = "lo"
        interface_index = socket.if_nametoindex(interface_name)
    except OSError as loopback_error:
        try:
            interfaces = socket.if_nameindex()
        except (AttributeError, OSError) as lookup_error:
            raise RuntimeError("test loopback interface could not be enumerated") from lookup_error
        match = next(
            ((name, index) for index, name in interfaces
             if "loopback" in name.casefold()),
            None)
        if match is None:
            raise RuntimeError("host exposes no discoverable loopback interface") from loopback_error
        interface_name, interface_index = match
    return IPv4InterfacePath(
        interface_name, "127.0.0.1", 8, "127.255.255.255", interface_index)
def make_test_loopback_ingress():
    return IngressPath.from_interface(make_test_loopback_path(),"127.0.0.1")
def install_test_loopback_enumerator():
    import lan_p2p_network_paths
    path=make_test_loopback_path()
    lan_p2p_network_paths.enumerate_ipv4_paths=lambda *args,**kwargs:(path,)
    return path
def record_verified_peer(db_path,receiver_scope,peer_id,peer_type,service_id,endpoint_ip,endpoint_port):
    from lan_p2p_core import record_peer,remember_peer_challenge,complete_peer_challenge
    path=make_test_loopback_path()
    ingress=IngressPath.from_interface(path,"127.0.0.1")
    if not record_peer(db_path,receiver_scope,peer_id,peer_type,service_id,
                       endpoint_ip,endpoint_port,"suspect",ingress_path=ingress): return False
    nonce=uuid.uuid4().hex
    if not remember_peer_challenge(db_path,receiver_scope,nonce,peer_id,endpoint_ip,
                                   endpoint_port,expected_path=path): return False
    return complete_peer_challenge(db_path,receiver_scope,nonce,peer_id,endpoint_ip,
                                   endpoint_port,peer_type,service_id,ingress_path=ingress)
